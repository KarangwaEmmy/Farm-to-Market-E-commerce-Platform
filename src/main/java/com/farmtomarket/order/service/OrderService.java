package com.farmtomarket.order.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmtomarket.audit.service.AuditService;
import com.farmtomarket.buyer.entity.BuyerProfile;
import com.farmtomarket.buyer.repository.BuyerProfileRepository;
import com.farmtomarket.cart.entity.CartItem;
import com.farmtomarket.cart.entity.ShoppingCart;
import com.farmtomarket.cart.repository.ShoppingCartRepository;
import com.farmtomarket.common.enums.ListingStatus;
import com.farmtomarket.common.enums.OrderStatus;
import com.farmtomarket.common.enums.SupplierOrderStatus;
import com.farmtomarket.common.exception.BusinessRuleException;
import com.farmtomarket.common.exception.ForbiddenOperationException;
import com.farmtomarket.common.exception.ResourceNotFoundException;
import com.farmtomarket.common.response.PageResponse;
import com.farmtomarket.config.FinanceProperties;
import com.farmtomarket.farmer.entity.FarmerProfile;
import com.farmtomarket.farmer.repository.FarmerProfileRepository;
import com.farmtomarket.inventory.service.InventoryService;
import com.farmtomarket.listing.entity.ProductListing;
import com.farmtomarket.listing.repository.ProductListingRepository;
import com.farmtomarket.listing.service.PricingService;
import com.farmtomarket.notification.service.NotificationService;
import com.farmtomarket.order.dto.CheckoutRequest;
import com.farmtomarket.order.dto.FarmerOrderResponse;
import com.farmtomarket.order.dto.OrderDetailResponse;
import com.farmtomarket.order.dto.OrderItemResponse;
import com.farmtomarket.order.dto.OrderSummaryResponse;
import com.farmtomarket.order.dto.ShipOrderRequest;
import com.farmtomarket.order.dto.SupplierOrderListItemResponse;
import com.farmtomarket.order.dto.SupplierOrderSummaryResponse;
import com.farmtomarket.order.entity.Order;
import com.farmtomarket.order.entity.OrderItem;
import com.farmtomarket.order.entity.OrderStatusHistory;
import com.farmtomarket.order.entity.SupplierOrder;
import com.farmtomarket.order.repository.OrderItemRepository;
import com.farmtomarket.order.repository.OrderRepository;
import com.farmtomarket.order.repository.OrderStatusHistoryRepository;
import com.farmtomarket.order.repository.SupplierOrderRepository;
import com.farmtomarket.shipment.service.ShipmentService;
import com.farmtomarket.user.entity.User;
import com.farmtomarket.user.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class OrderService {

    private static final DateTimeFormatter NUMBER_STAMP = DateTimeFormatter.ofPattern("yyMMddHHmmss");

    private final OrderRepository orderRepository;
    private final SupplierOrderRepository supplierOrderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final BuyerProfileRepository buyerProfileRepository;
    private final FarmerProfileRepository farmerProfileRepository;
    private final ShoppingCartRepository cartRepository;
    private final ProductListingRepository listingRepository;
    private final InventoryService inventoryService;
    private final PricingService pricingService;
    private final ShipmentService shipmentService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final FinanceProperties finance;
    private final UserRepository userRepository;

    @Transactional
    public OrderDetailResponse checkout(Long userId, CheckoutRequest request) {
        BuyerProfile buyer = requireBuyer(userId);
        if (request.idempotencyKey() != null) {
            Order existing = orderRepository
                    .findByIdempotencyKeyAndBuyerId(request.idempotencyKey(), buyer.getId())
                    .orElse(null);
            if (existing != null) {
                return toDetail(existing);
            }
        }

        ShoppingCart cart = cartRepository.findForBuyer(buyer.getId())
                .orElseThrow(() -> new BusinessRuleException("Your cart is empty."));
        if (cart.getItems().isEmpty()) {
            throw new BusinessRuleException("Your cart is empty.");
        }

        List<PreparedLine> prepared = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (CartItem cartItem : cart.getItems()) {
            ProductListing listing = cartItem.getListing();
            if (listing.getStatus() != ListingStatus.APPROVED) {
                throw new BusinessRuleException("Listing '" + listing.getTitle() + "' is no longer available.");
            }
            if (listing.getExpiryDate() != null && listing.getExpiryDate().isBefore(LocalDate.now())) {
                throw new BusinessRuleException("Listing '" + listing.getTitle() + "' has expired.");
            }
            PricingService.AppliedPrice price = pricingService.priceFor(listing, cartItem.getQuantity());
            BigDecimal lineTotal = price.unitPrice().multiply(cartItem.getQuantity())
                    .setScale(2, RoundingMode.HALF_UP);
            prepared.add(new PreparedLine(cartItem, price.unitPrice(), lineTotal));
            subtotal = subtotal.add(lineTotal);
        }

        BigDecimal deliveryFee = subtotal.compareTo(finance.freeDeliveryThreshold()) >= 0
                ? BigDecimal.ZERO
                : finance.deliveryFee();
        BigDecimal tax = subtotal.multiply(BigDecimal.valueOf(finance.vatRate()))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(deliveryFee).add(tax);

        Order order = new Order();
        order.setOrderNumber(generateOrderNumber());
        order.setBuyer(buyer);
        order.setStatus(OrderStatus.PLACED);
        order.setSubtotal(subtotal);
        order.setDeliveryFee(deliveryFee);
        order.setTaxAmount(tax);
        order.setTotalAmount(total);
        order.setCurrency(finance.currency());
        order.setDeliveryRecipient(request.deliveryRecipient().trim());
        order.setDeliveryPhone(request.deliveryPhone().trim());
        order.setDeliveryAddress(request.deliveryAddress().trim());
        order.setDeliveryDistrict(request.deliveryDistrict().trim());
        order.setNotes(request.notes());
        order.setIdempotencyKey(request.idempotencyKey());
        orderRepository.save(order);

        Map<Long, List<PreparedLine>> byFarmer = new LinkedHashMap<>();
        for (PreparedLine line : prepared) {
            byFarmer.computeIfAbsent(line.cartItem().getListing().getFarmer().getId(),
                    key -> new ArrayList<>()).add(line);
        }

        List<SupplierOrder> supplierOrders = new ArrayList<>();
        int sequence = 1;
        for (List<PreparedLine> lines : byFarmer.values()) {
            lines.sort(Comparator.comparing(line -> line.cartItem().getListing().getId()));
            ProductListing firstListing = lines.get(0).cartItem().getListing();
            BigDecimal supplierSubtotal = lines.stream()
                    .map(PreparedLine::lineTotal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            SupplierOrder supplierOrder = new SupplierOrder();
            supplierOrder.setSupplierOrderNumber("SO-" + order.getOrderNumber().substring(4)
                    + "-" + String.format("%02d", sequence++));
            supplierOrder.setOrder(order);
            supplierOrder.setFarmer(firstListing.getFarmer());
            supplierOrder.setStatus(SupplierOrderStatus.PENDING_CONFIRMATION);
            supplierOrder.setSubtotal(supplierSubtotal);
            supplierOrderRepository.save(supplierOrder);
            supplierOrders.add(supplierOrder);
            recordHistory("SUPPLIER_ORDER", supplierOrder.getPublicId().toString(), null,
                    SupplierOrderStatus.PENDING_CONFIRMATION.name(), "Awaiting farmer confirmation", userId);

            for (PreparedLine line : lines) {
                ProductListing listing = line.cartItem().getListing();
                OrderItem item = new OrderItem();
                item.setOrder(order);
                item.setSupplierOrder(supplierOrder);
                item.setListing(listing);
                item.setProductName(listing.getProduct().getName());
                item.setFarmName(listing.getFarm().getName());
                item.setUnitCode(listing.getUnit().getCode());
                item.setQuantity(line.cartItem().getQuantity());
                item.setUnitPrice(line.unitPrice());
                item.setLineTotal(line.lineTotal());
                orderItemRepository.save(item);
            }
        }

        List<OrderItem> allItems = new ArrayList<>();
        for (SupplierOrder supplierOrder : supplierOrders) {
            allItems.addAll(orderItemRepository.findBySupplierOrderIdOrderById(supplierOrder.getId()));
        }
        allItems.sort(Comparator.comparing(item -> item.getListing().getId()));
        for (OrderItem item : allItems) {
            inventoryService.reserve(item.getListing(), item, item.getQuantity(), userId);
        }

        cart.getItems().clear();
        cartRepository.save(cart);

        recordHistory("ORDER", order.getPublicId().toString(), null, OrderStatus.PLACED.name(),
                "Order placed with " + supplierOrders.size() + " supplier(s)", userId);
        auditService.log(userId, "ORDER_PLACE", "Order", order.getPublicId().toString(),
                "Order " + order.getOrderNumber() + " placed, total " + total + " " + order.getCurrency());
        notificationService.notify(buyer.getUser().getId(), "Order placed",
                "Your order " + order.getOrderNumber() + " has been placed with "
                        + supplierOrders.size() + " farmer(s).",
                "ORDER_PLACED");
        for (SupplierOrder supplierOrder : supplierOrders) {
            notificationService.notify(supplierOrder.getFarmer().getUser().getId(), "New order received",
                    "Order " + order.getOrderNumber() + " includes produce from your farm.",
                    "SUPPLIER_ORDER_NEW");
        }
        return toDetail(order);
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> buyerOrders(Long userId, OrderStatus status, int page, int size) {
        BuyerProfile buyer = requireBuyer(userId);
        Pageable pageable = PageRequest.of(Math.max(page, 0), clampSize(size),
                Sort.by(Sort.Direction.DESC, "placedAt"));
        Page<Order> orders = status == null
                ? orderRepository.findByBuyerId(buyer.getId(), pageable)
                : orderRepository.findByBuyerIdAndStatus(buyer.getId(), status, pageable);
        return PageResponse.from(orders, order -> new OrderSummaryResponse(order.getPublicId(),
                order.getOrderNumber(), order.getStatus().name(), order.getTotalAmount(),
                order.getCurrency(), order.getPlacedAt()));
    }

    @Transactional(readOnly = true)
    public OrderDetailResponse buyerOrderDetail(Long userId, boolean admin, UUID publicId) {
        Order order = loadOrder(publicId);
        if (!admin && !order.getBuyer().getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("You do not have access to this order.");
        }
        return toDetail(order);
    }

    @Transactional
    public OrderDetailResponse cancelBuyerOrder(Long userId, UUID publicId) {
        Order order = loadOrder(publicId);
        if (!order.getBuyer().getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("You do not have access to this order.");
        }
        if (order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.COMPLETED) {
            throw new BusinessRuleException("This order can no longer be cancelled.");
        }
        List<SupplierOrder> supplierOrders = supplierOrderRepository.findByOrderIdOrderById(order.getId());
        boolean progressed = supplierOrders.stream()
                .anyMatch(supplierOrder -> supplierOrder.getStatus() != SupplierOrderStatus.PENDING_CONFIRMATION
                        && supplierOrder.getStatus() != SupplierOrderStatus.CANCELLED
                        && supplierOrder.getStatus() != SupplierOrderStatus.REJECTED);
        if (progressed) {
            throw new BusinessRuleException(
                    "A farmer has already confirmed this order, so it can no longer be cancelled online.");
        }
        supplierOrders.sort(Comparator.comparing(SupplierOrder::getId));
        for (SupplierOrder supplierOrder : supplierOrders) {
            if (supplierOrder.getStatus() == SupplierOrderStatus.PENDING_CONFIRMATION) {
                for (OrderItem item : sortedItems(supplierOrder)) {
                    inventoryService.releaseForOrderItem(item, userId);
                }
                supplierOrder.setStatus(SupplierOrderStatus.CANCELLED);
                supplierOrderRepository.save(supplierOrder);
                recordHistory("SUPPLIER_ORDER", supplierOrder.getPublicId().toString(),
                        SupplierOrderStatus.PENDING_CONFIRMATION.name(),
                        SupplierOrderStatus.CANCELLED.name(), "Buyer cancelled the order", userId);
                notificationService.notify(supplierOrder.getFarmer().getUser().getId(),
                        "Order cancelled", "Buyer cancelled order " + order.getOrderNumber() + ".",
                        "SUPPLIER_ORDER_CANCELLED");
            }
        }
        order.setStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);
        recordHistory("ORDER", order.getPublicId().toString(), OrderStatus.PLACED.name(),
                OrderStatus.CANCELLED.name(), "Cancelled by buyer", userId);
        auditService.log(userId, "ORDER_CANCEL", "Order", order.getPublicId().toString(),
                "Order " + order.getOrderNumber() + " cancelled by buyer.");
        return toDetail(order);
    }

    @Transactional(readOnly = true)
    public PageResponse<SupplierOrderListItemResponse> farmerOrders(Long userId, SupplierOrderStatus status,
                                                                    int page, int size) {
        FarmerProfile farmer = requireFarmer(userId);
        Pageable pageable = PageRequest.of(Math.max(page, 0), clampSize(size),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<SupplierOrder> supplierOrders = status == null
                ? supplierOrderRepository.findByFarmerId(farmer.getId(), pageable)
                : supplierOrderRepository.findByFarmerIdAndStatus(farmer.getId(), status, pageable);
        return PageResponse.from(supplierOrders, supplierOrder -> new SupplierOrderListItemResponse(
                supplierOrder.getPublicId(),
                supplierOrder.getSupplierOrderNumber(),
                supplierOrder.getOrder().getOrderNumber(),
                supplierOrder.getOrder().getBuyer().getUser().fullName(),
                supplierOrder.getStatus().name(),
                supplierOrder.getSubtotal(),
                orderItemRepository.findBySupplierOrderIdOrderById(supplierOrder.getId()).size(),
                supplierOrder.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public FarmerOrderResponse farmerOrderDetail(Long userId, boolean admin, UUID publicId) {
        SupplierOrder supplierOrder = loadSupplierOrder(publicId);
        if (!admin && !supplierOrder.getFarmer().getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("You do not have access to this order.");
        }
        return toFarmerOrder(supplierOrder);
    }

    @Transactional
    public FarmerOrderResponse confirm(Long userId, UUID publicId, String note) {
        SupplierOrder supplierOrder = requireFarmerOrder(userId, publicId);
        requireStatus(supplierOrder, SupplierOrderStatus.PENDING_CONFIRMATION,
                "Only orders awaiting confirmation can be confirmed.");
        transition(supplierOrder, SupplierOrderStatus.CONFIRMED, note, userId);
        refreshOrderStatus(supplierOrder.getOrder());
        notificationService.notify(supplierOrder.getOrder().getBuyer().getUser().getId(),
                "Order confirmed", "Your order " + supplierOrder.getOrder().getOrderNumber()
                        + " was confirmed by " + supplierOrder.getFarmer().getBusinessName() + ".",
                "SUPPLIER_ORDER_CONFIRMED");
        return toFarmerOrder(supplierOrder);
    }

    @Transactional
    public FarmerOrderResponse prepare(Long userId, UUID publicId, String note) {
        SupplierOrder supplierOrder = requireFarmerOrder(userId, publicId);
        requireStatus(supplierOrder, SupplierOrderStatus.CONFIRMED,
                "Only confirmed orders can move to preparation.");
        transition(supplierOrder, SupplierOrderStatus.PREPARING, note, userId);
        refreshOrderStatus(supplierOrder.getOrder());
        return toFarmerOrder(supplierOrder);
    }

    @Transactional
    public FarmerOrderResponse reject(Long userId, UUID publicId, String reason) {
        SupplierOrder supplierOrder = requireFarmerOrder(userId, publicId);
        if (supplierOrder.getStatus() != SupplierOrderStatus.PENDING_CONFIRMATION
                && supplierOrder.getStatus() != SupplierOrderStatus.CONFIRMED) {
            throw new BusinessRuleException("This order can no longer be rejected.");
        }
        SupplierOrderStatus previous = supplierOrder.getStatus();
        for (OrderItem item : sortedItems(supplierOrder)) {
            inventoryService.releaseForOrderItem(item, userId);
        }
        supplierOrder.setStatus(SupplierOrderStatus.REJECTED);
        supplierOrder.setRejectionReason(reason);
        supplierOrderRepository.save(supplierOrder);
        recordHistory("SUPPLIER_ORDER", supplierOrder.getPublicId().toString(), previous.name(),
                SupplierOrderStatus.REJECTED.name(), reason, userId);
        refreshOrderStatus(supplierOrder.getOrder());
        auditService.log(userId, "SUPPLIER_ORDER_REJECT", "SupplierOrder",
                supplierOrder.getPublicId().toString(), "Rejected: " + reason);
        notificationService.notify(supplierOrder.getOrder().getBuyer().getUser().getId(),
                "Order rejected", "A supplier rejected part of order "
                        + supplierOrder.getOrder().getOrderNumber() + ". Reason: " + reason,
                "SUPPLIER_ORDER_REJECTED");
        return toFarmerOrder(supplierOrder);
    }

    @Transactional
    public FarmerOrderResponse ship(Long userId, UUID publicId, ShipOrderRequest request) {
        SupplierOrder supplierOrder = requireFarmerOrder(userId, publicId);
        requireStatus(supplierOrder, SupplierOrderStatus.PREPARING,
                "Only orders in preparation can be shipped.");
        shipmentService.create(supplierOrder, request);
        transition(supplierOrder, SupplierOrderStatus.SHIPPED, "Handed to "
                + request.logisticsProvider().trim(), userId);
        refreshOrderStatus(supplierOrder.getOrder());
        notificationService.notify(supplierOrder.getOrder().getBuyer().getUser().getId(),
                "Order shipped", "Your order " + supplierOrder.getOrder().getOrderNumber()
                        + " is on its way via " + request.logisticsProvider() + ".",
                "SUPPLIER_ORDER_SHIPPED");
        return toFarmerOrder(supplierOrder);
    }

    @Transactional
    public FarmerOrderResponse deliver(Long userId, UUID publicId) {
        SupplierOrder supplierOrder = requireFarmerOrder(userId, publicId);
        requireStatus(supplierOrder, SupplierOrderStatus.SHIPPED,
                "Only shipped orders can be marked as delivered.");
        for (OrderItem item : sortedItems(supplierOrder)) {
            inventoryService.confirmSaleForOrderItem(item, userId);
            ProductListing listing = item.getListing();
            listing.setSoldQuantity(listing.getSoldQuantity().add(item.getQuantity()));
            listingRepository.save(listing);
        }
        shipmentService.markDelivered(supplierOrder);
        transition(supplierOrder, SupplierOrderStatus.DELIVERED, "Delivered to buyer", userId);
        refreshOrderStatus(supplierOrder.getOrder());
        auditService.log(userId, "SUPPLIER_ORDER_DELIVER", "SupplierOrder",
                supplierOrder.getPublicId().toString(), "Delivered to buyer.");
        notificationService.notify(supplierOrder.getOrder().getBuyer().getUser().getId(),
                "Order delivered", "Order " + supplierOrder.getOrder().getOrderNumber()
                        + " was delivered by " + supplierOrder.getFarmer().getBusinessName() + ".",
                "SUPPLIER_ORDER_DELIVERED");
        return toFarmerOrder(supplierOrder);
    }

    private void transition(SupplierOrder supplierOrder, SupplierOrderStatus target, String note, Long actorId) {
        SupplierOrderStatus previous = supplierOrder.getStatus();
        supplierOrder.setStatus(target);
        supplierOrderRepository.save(supplierOrder);
        recordHistory("SUPPLIER_ORDER", supplierOrder.getPublicId().toString(), previous.name(),
                target.name(), note, actorId);
        auditService.log(actorId, "SUPPLIER_ORDER_" + target.name(), "SupplierOrder",
                supplierOrder.getPublicId().toString(), note);
    }

    private void refreshOrderStatus(Order order) {
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return;
        }
        List<SupplierOrder> supplierOrders = supplierOrderRepository.findByOrderIdOrderById(order.getId());
        if (supplierOrders.isEmpty()) {
            return;
        }
        boolean allDelivered = supplierOrders.stream()
                .allMatch(supplierOrder -> supplierOrder.getStatus() == SupplierOrderStatus.DELIVERED);
        boolean allTerminal = supplierOrders.stream()
                .allMatch(supplierOrder -> supplierOrder.getStatus().isTerminal());
        boolean allCancelled = supplierOrders.stream()
                .allMatch(supplierOrder -> supplierOrder.getStatus() == SupplierOrderStatus.CANCELLED
                        || supplierOrder.getStatus() == SupplierOrderStatus.REJECTED);
        boolean processing = supplierOrders.stream()
                .anyMatch(supplierOrder -> supplierOrder.getStatus() == SupplierOrderStatus.CONFIRMED
                        || supplierOrder.getStatus() == SupplierOrderStatus.PREPARING
                        || supplierOrder.getStatus() == SupplierOrderStatus.SHIPPED);

        OrderStatus target;
        if (allCancelled) {
            target = OrderStatus.CANCELLED;
        } else if (allDelivered) {
            target = OrderStatus.COMPLETED;
        } else if (allTerminal) {
            target = OrderStatus.PARTIALLY_FULFILLED;
        } else if (processing) {
            target = OrderStatus.PROCESSING;
        } else {
            target = OrderStatus.PLACED;
        }
        if (order.getStatus() != target) {
            OrderStatus previous = order.getStatus();
            order.setStatus(target);
            orderRepository.save(order);
            recordHistory("ORDER", order.getPublicId().toString(), previous.name(), target.name(),
                    "Aggregated from supplier order statuses", null);
        }
    }

    private void recordHistory(String entityType, String entityId, String from, String to,
                               String note, Long actorId) {
        User actor = actorId == null ? null : userRepository.getReferenceById(actorId);
        historyRepository.save(new OrderStatusHistory(entityType, entityId, from, to, note, actor));
    }

    private List<OrderItem> sortedItems(SupplierOrder supplierOrder) {
        List<OrderItem> items = new ArrayList<>(
                orderItemRepository.findBySupplierOrderIdOrderById(supplierOrder.getId()));
        items.sort(Comparator.comparing(item -> item.getListing().getId()));
        return items;
    }

    private Order loadOrder(UUID publicId) {
        return orderRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));
    }

    private SupplierOrder loadSupplierOrder(UUID publicId) {
        return supplierOrderRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier order not found."));
    }

    private SupplierOrder requireFarmerOrder(Long userId, UUID publicId) {
        SupplierOrder supplierOrder = loadSupplierOrder(publicId);
        if (!supplierOrder.getFarmer().getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("You do not have access to this order.");
        }
        return supplierOrder;
    }

    private void requireStatus(SupplierOrder supplierOrder, SupplierOrderStatus required, String message) {
        if (supplierOrder.getStatus() != required) {
            throw new BusinessRuleException(message + " Current status: " + supplierOrder.getStatus() + ".");
        }
    }

    private BuyerProfile requireBuyer(Long userId) {
        return buyerProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ForbiddenOperationException("A buyer profile is required."));
    }

    private FarmerProfile requireFarmer(Long userId) {
        return farmerProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ForbiddenOperationException("A farmer profile is required."));
    }

    private OrderDetailResponse toDetail(Order order) {
        List<SupplierOrder> supplierOrders = supplierOrderRepository.findByOrderIdOrderById(order.getId());
        List<SupplierOrderSummaryResponse> summaries = supplierOrders.stream()
                .map(supplierOrder -> {
                    List<OrderItemResponse> items = orderItemRepository
                            .findBySupplierOrderIdOrderById(supplierOrder.getId()).stream()
                            .map(this::toItemResponse)
                            .toList();
                    var shipment = shipmentService.findForSupplierOrder(supplierOrder);
                    return new SupplierOrderSummaryResponse(
                            supplierOrder.getPublicId(),
                            supplierOrder.getSupplierOrderNumber(),
                            supplierOrder.getFarmer().getPublicId(),
                            supplierOrder.getFarmer().getBusinessName(),
                            supplierOrder.getStatus().name(),
                            supplierOrder.getSubtotal(),
                            supplierOrder.getRejectionReason(),
                            shipment == null ? null : shipment.trackingNumber(),
                            shipment == null ? null : shipment.status(),
                            items);
                })
                .toList();
        return new OrderDetailResponse(
                order.getPublicId(),
                order.getOrderNumber(),
                order.getStatus().name(),
                order.getSubtotal(),
                order.getDeliveryFee(),
                order.getTaxAmount(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getDeliveryRecipient(),
                order.getDeliveryPhone(),
                order.getDeliveryAddress(),
                order.getDeliveryDistrict(),
                order.getNotes(),
                order.getPlacedAt(),
                summaries);
    }

    private FarmerOrderResponse toFarmerOrder(SupplierOrder supplierOrder) {
        Order order = supplierOrder.getOrder();
        List<OrderItemResponse> items = orderItemRepository
                .findBySupplierOrderIdOrderById(supplierOrder.getId()).stream()
                .map(this::toItemResponse)
                .toList();
        return new FarmerOrderResponse(
                supplierOrder.getPublicId(),
                supplierOrder.getSupplierOrderNumber(),
                order.getOrderNumber(),
                supplierOrder.getStatus().name(),
                supplierOrder.getSubtotal(),
                supplierOrder.getRejectionReason(),
                order.getBuyer().getUser().fullName(),
                order.getBuyer().getBusinessName(),
                order.getBuyer().getUser().getPhone(),
                order.getDeliveryRecipient(),
                order.getDeliveryPhone(),
                order.getDeliveryAddress(),
                order.getDeliveryDistrict(),
                order.getNotes(),
                order.getPlacedAt(),
                items,
                shipmentService.findForSupplierOrder(supplierOrder));
    }

    private OrderItemResponse toItemResponse(OrderItem item) {
        return new OrderItemResponse(item.getPublicId(), item.getListing().getPublicId(),
                item.getProductName(), item.getFarmName(), item.getUnitCode(), item.getQuantity(),
                item.getUnitPrice(), item.getLineTotal());
    }

    private String generateOrderNumber() {
        return "ORD-" + NUMBER_STAMP.format(LocalDateTime.now(ZoneOffset.UTC))
                + "-" + ThreadLocalRandom.current().nextInt(1000, 10000);
    }

    private int clampSize(int size) {
        return Math.min(Math.max(size, 1), 100);
    }

    private record PreparedLine(CartItem cartItem, BigDecimal unitPrice, BigDecimal lineTotal) {
    }
}

package com.farmtomarket.report.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmtomarket.buyer.entity.BuyerProfile;
import com.farmtomarket.buyer.repository.BuyerProfileRepository;
import com.farmtomarket.common.enums.FarmerVerificationStatus;
import com.farmtomarket.common.enums.ListingStatus;
import com.farmtomarket.common.enums.OrderStatus;
import com.farmtomarket.common.enums.SupplierOrderStatus;
import com.farmtomarket.common.exception.BadRequestException;
import com.farmtomarket.common.exception.ForbiddenOperationException;
import com.farmtomarket.config.FinanceProperties;
import com.farmtomarket.farmer.entity.FarmerProfile;
import com.farmtomarket.farmer.repository.FarmerProfileRepository;
import com.farmtomarket.inventory.repository.InventoryRepository;
import com.farmtomarket.listing.repository.ProductListingRepository;
import com.farmtomarket.order.entity.Order;
import com.farmtomarket.order.entity.SupplierOrder;
import com.farmtomarket.order.repository.OrderRepository;
import com.farmtomarket.order.repository.SupplierOrderRepository;
import com.farmtomarket.report.dto.AdminReportResponse;
import com.farmtomarket.report.dto.BuyerReportResponse;
import com.farmtomarket.report.dto.FarmerReportResponse;
import com.farmtomarket.report.dto.SalesPointResponse;
import com.farmtomarket.report.dto.SalesReportResponse;
import com.farmtomarket.user.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final UserRepository userRepository;
    private final FarmerProfileRepository farmerProfileRepository;
    private final BuyerProfileRepository buyerProfileRepository;
    private final ProductListingRepository listingRepository;
    private final OrderRepository orderRepository;
    private final SupplierOrderRepository supplierOrderRepository;
    private final InventoryRepository inventoryRepository;
    private final FinanceProperties finance;

    @Transactional(readOnly = true)
    public AdminReportResponse adminSummary() {
        long totalUsers = userRepository.count();
        long farmers = userRepository.countByRoleCode("FARMER");
        long buyers = userRepository.countByRoleCode("BUYER");
        long pendingFarmers = farmerProfileRepository.countByVerificationStatus(FarmerVerificationStatus.PENDING);
        long activeListings = listingRepository.countActive();
        long pendingListings = listingRepository.countByStatus(ListingStatus.PENDING_APPROVAL);
        long totalOrders = orderRepository.count();
        long openOrders = totalOrders - orderRepository.countByStatus(OrderStatus.COMPLETED)
                - orderRepository.countByStatus(OrderStatus.CANCELLED);
        BigDecimal gmv = orderRepository.sumMarketplaceSales(OrderStatus.CANCELLED);
        BigDecimal commission = gmv.multiply(BigDecimal.valueOf(finance.commissionRate()))
                .setScale(2, RoundingMode.HALF_UP);
        long lowStock = inventoryRepository.findLowStock(null).size();
        return new AdminReportResponse(totalUsers, farmers, buyers, pendingFarmers, activeListings,
                pendingListings, totalOrders, Math.max(openOrders, 0), gmv, commission, lowStock);
    }

    @Transactional(readOnly = true)
    public FarmerReportResponse farmerSummary(Long userId) {
        FarmerProfile farmer = requireFarmer(userId);
        long activeListings = listingRepository.countByFarmerIdAndStatus(farmer.getId(), ListingStatus.APPROVED);
        long totalListings = listingRepository.countByFarmerId(farmer.getId());
        long totalOrders = supplierOrderRepository.countByFarmerId(farmer.getId());
        long pendingOrders = supplierOrderRepository.countByFarmerIdAndStatus(farmer.getId(),
                SupplierOrderStatus.PENDING_CONFIRMATION);
        BigDecimal deliveredSales = supplierOrderRepository.sumSubtotalByFarmerAndStatus(farmer.getId(),
                SupplierOrderStatus.DELIVERED);
        BigDecimal commission = deliveredSales.multiply(BigDecimal.valueOf(finance.commissionRate()))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal stockValue = inventoryRepository.sumStockValue(farmer.getId());
        long lowStock = inventoryRepository.findLowStock(farmer.getId()).size();
        return new FarmerReportResponse(farmer.getPublicId(), activeListings, totalListings, totalOrders,
                pendingOrders, deliveredSales, commission, stockValue, lowStock);
    }

    @Transactional(readOnly = true)
    public BuyerReportResponse buyerSummary(Long userId) {
        BuyerProfile buyer = buyerProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ForbiddenOperationException("A buyer profile is required."));
        long totalOrders = orderRepository.countByBuyerId(buyer.getId());
        long openOrders = totalOrders - orderRepository.countByBuyerIdAndStatus(buyer.getId(),
                OrderStatus.COMPLETED) - orderRepository.countByBuyerIdAndStatus(buyer.getId(),
                OrderStatus.CANCELLED);
        BigDecimal spend = orderRepository.sumBuyerSpend(buyer.getId(), OrderStatus.CANCELLED);
        return new BuyerReportResponse(totalOrders, Math.max(openOrders, 0), spend);
    }

    @Transactional(readOnly = true)
    public SalesReportResponse adminSales(LocalDate from, LocalDate to) {
        Period period = resolvePeriod(from, to);
        List<Order> orders = orderRepository.findInPeriod(period.from(), period.to()).stream()
                .filter(order -> order.getStatus() != OrderStatus.CANCELLED)
                .toList();
        Map<LocalDate, BigDecimal> salesByDay = new LinkedHashMap<>();
        Map<LocalDate, Long> ordersByDay = new LinkedHashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Order order : orders) {
            LocalDate day = order.getPlacedAt().atZone(ZoneOffset.UTC).toLocalDate();
            salesByDay.merge(day, order.getTotalAmount(), BigDecimal::add);
            ordersByDay.merge(day, 1L, Long::sum);
            total = total.add(order.getTotalAmount());
        }
        return build(period, total, orders.size(), salesByDay, ordersByDay);
    }

    @Transactional(readOnly = true)
    public SalesReportResponse farmerSales(Long userId, LocalDate from, LocalDate to) {
        FarmerProfile farmer = requireFarmer(userId);
        Period period = resolvePeriod(from, to);
        List<SupplierOrder> supplierOrders = supplierOrderRepository.findInPeriod(period.from(), period.to())
                .stream()
                .filter(supplierOrder -> supplierOrder.getFarmer().getId().equals(farmer.getId()))
                .filter(supplierOrder -> supplierOrder.getStatus() != SupplierOrderStatus.REJECTED
                        && supplierOrder.getStatus() != SupplierOrderStatus.CANCELLED)
                .toList();
        Map<LocalDate, BigDecimal> salesByDay = new LinkedHashMap<>();
        Map<LocalDate, Long> ordersByDay = new LinkedHashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        for (SupplierOrder supplierOrder : supplierOrders) {
            LocalDate day = supplierOrder.getOrder().getPlacedAt().atZone(ZoneOffset.UTC).toLocalDate();
            salesByDay.merge(day, supplierOrder.getSubtotal(), BigDecimal::add);
            ordersByDay.merge(day, 1L, Long::sum);
            total = total.add(supplierOrder.getSubtotal());
        }
        return build(period, total, supplierOrders.size(), salesByDay, ordersByDay);
    }

    private SalesReportResponse build(Period period, BigDecimal total, long count,
                                      Map<LocalDate, BigDecimal> salesByDay,
                                      Map<LocalDate, Long> ordersByDay) {
        List<SalesPointResponse> points = new ArrayList<>();
        salesByDay.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> points.add(new SalesPointResponse(entry.getKey(), entry.getValue(),
                        ordersByDay.getOrDefault(entry.getKey(), 0L))));
        return new SalesReportResponse(period.from(), period.to(), total, count, points);
    }

    private Period resolvePeriod(LocalDate from, LocalDate to) {
        LocalDate end = to == null ? LocalDate.now(ZoneOffset.UTC) : to;
        LocalDate start = from == null ? end.minusDays(29) : from;
        if (end.isBefore(start)) {
            throw new BadRequestException("'from' date must be on or before 'to' date.");
        }
        return new Period(start.atStartOfDay().toInstant(ZoneOffset.UTC),
                end.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC));
    }

    private FarmerProfile requireFarmer(Long userId) {
        return farmerProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ForbiddenOperationException("A farmer profile is required."));
    }

    private record Period(Instant from, Instant to) {
    }
}

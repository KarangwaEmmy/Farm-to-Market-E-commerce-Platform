package com.farmtomarket.bootstrap;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmtomarket.buyer.entity.BuyerProfile;
import com.farmtomarket.buyer.repository.BuyerProfileRepository;
import com.farmtomarket.cart.dto.AddCartItemRequest;
import com.farmtomarket.cart.service.CartService;
import com.farmtomarket.category.entity.ProductCategory;
import com.farmtomarket.category.repository.ProductCategoryRepository;
import com.farmtomarket.common.enums.BuyerType;
import com.farmtomarket.common.enums.FarmerVerificationStatus;
import com.farmtomarket.common.enums.FarmCropStatus;
import com.farmtomarket.common.enums.ListingStatus;
import com.farmtomarket.common.enums.OwnershipType;
import com.farmtomarket.common.enums.UserStatus;
import com.farmtomarket.config.FinanceProperties;
import com.farmtomarket.farm.entity.Crop;
import com.farmtomarket.farm.entity.Farm;
import com.farmtomarket.farm.entity.FarmCrop;
import com.farmtomarket.farm.repository.CropRepository;
import com.farmtomarket.farm.repository.FarmCropRepository;
import com.farmtomarket.farm.repository.FarmRepository;
import com.farmtomarket.farmer.entity.FarmerProfile;
import com.farmtomarket.farmer.repository.FarmerProfileRepository;
import com.farmtomarket.inventory.service.InventoryService;
import com.farmtomarket.listing.entity.ListingPriceTier;
import com.farmtomarket.listing.entity.PriceHistory;
import com.farmtomarket.listing.entity.ProductListing;
import com.farmtomarket.listing.repository.PriceHistoryRepository;
import com.farmtomarket.listing.repository.ProductListingRepository;
import com.farmtomarket.order.dto.CheckoutRequest;
import com.farmtomarket.order.dto.OrderDetailResponse;
import com.farmtomarket.order.dto.SupplierOrderSummaryResponse;
import com.farmtomarket.order.service.OrderService;
import com.farmtomarket.product.entity.MeasurementUnit;
import com.farmtomarket.product.entity.Product;
import com.farmtomarket.product.entity.ProductGrade;
import com.farmtomarket.product.repository.MeasurementUnitRepository;
import com.farmtomarket.product.repository.ProductGradeRepository;
import com.farmtomarket.product.repository.ProductRepository;
import com.farmtomarket.user.entity.Role;
import com.farmtomarket.user.entity.User;
import com.farmtomarket.user.repository.RoleRepository;
import com.farmtomarket.user.repository.UserRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class DemoDataService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final FarmerProfileRepository farmerProfileRepository;
    private final BuyerProfileRepository buyerProfileRepository;
    private final FarmRepository farmRepository;
    private final FarmCropRepository farmCropRepository;
    private final CropRepository cropRepository;
    private final ProductRepository productRepository;
    private final ProductCategoryRepository categoryRepository;
    private final MeasurementUnitRepository unitRepository;
    private final ProductGradeRepository gradeRepository;
    private final ProductListingRepository listingRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final InventoryService inventoryService;
    private final CartService cartService;
    private final OrderService orderService;
    private final PasswordEncoder passwordEncoder;
    private final FinanceProperties finance;

    @Transactional
    public SeedContext seedCatalogue() {
        if (userRepository.count() > 0) {
            return null;
        }
        Role adminRole = roleRepository.findByCode("ADMIN").orElseThrow();
        Role farmerRole = roleRepository.findByCode("FARMER").orElseThrow();
        Role buyerRole = roleRepository.findByCode("BUYER").orElseThrow();

        User admin = createUser("admin@farmtomarket.rw", "Admin@12345", "Platform", "Administrator",
                "+250788000001", adminRole);
        User farmerAlice = createUser("alice@farmtomarket.rw", "Farmer@12345", "Alice", "Uwase",
                "+250788000002", farmerRole);
        User farmerEric = createUser("eric@farmtomarket.rw", "Farmer@12345", "Eric", "Habimana",
                "+250788000003", farmerRole);
        User buyer = createUser("buyer@farmtomarket.rw", "Buyer@12345", "Diane", "Mukamana",
                "+250788000004", buyerRole);
        createUser("household@farmtomarket.rw", "Buyer@12345", "Patrick", "Nshimiyimana",
                "+250788000005", buyerRole);

        FarmerProfile aliceProfile = createFarmer(farmerAlice, "Kigali Fresh Produce",
                "1200050012345678", "Family-run cooperative supplying fresh vegetables to Kigali retailers.",
                "Gasabo", admin);
        FarmerProfile ericProfile = createFarmer(farmerEric, "Musanze Highland Farms",
                "1200050087654321", "Highland farm specialising in potatoes, maize and coffee.",
                "Musanze", admin);

        BuyerProfile buyerProfile = new BuyerProfile();
        buyerProfile.setUser(buyer);
        buyerProfile.setBusinessName("Kigali Grocers Ltd");
        buyerProfile.setBuyerType(BuyerType.RETAILER);
        buyerProfile.setTinNumber("102345678");
        buyerProfileRepository.save(buyerProfile);

        Farm aliceFarm = createFarm(aliceProfile, "Kinyinya Valley Farm",
                "Irrigated valley plots producing tomatoes and leafy greens.", "KG 11 Ave", "Gasabo",
                "Kinyinya", new BigDecimal("-1.953600"), new BigDecimal("30.109400"),
                new BigDecimal("4.50"), OwnershipType.OWNED);
        Farm ericFarm = createFarm(ericProfile, "Kinigi Highland Farm",
                "Cool highland fields for potatoes, maize and coffee.", "Musanze-Ruhengeri Rd", "Musanze",
                "Kinigi", new BigDecimal("-1.431200"), new BigDecimal("29.592300"),
                new BigDecimal("8.20"), OwnershipType.OWNED);

        seedFarmCrops(aliceFarm, "Tomato", "Leafy Greens");
        seedFarmCrops(ericFarm, "Irish Potato", "Maize");

        Map<String, Product> products = seedProducts();

        ProductListing tomatoListing = null;
        ProductListing potatoListing = null;
        if (listingRepository.count() == 0) {
            tomatoListing = createListing(aliceProfile, aliceFarm, products.get("Tomatoes"),
                    "Vine-Ripened Tomatoes - Grade A", 2500, "https://placehold.co/600x400?text=Tomatoes",
                    new BigDecimal("20"), new BigDecimal("900"), new BigDecimal("100"), admin.getId(),
                    tier("20", "99", "2400"), tier("100", "299", "2200"), tier("300", null, "2000"));
            createListing(aliceProfile, aliceFarm, products.get("Leafy Greens"),
                    "Fresh Leafy Greens Bundle", 700, "https://placehold.co/600x400?text=Leafy+Greens",
                    new BigDecimal("5"), new BigDecimal("400"), new BigDecimal("50"), admin.getId(),
                    tier("5", "49", "650"), tier("50", null, "580"));
            createListing(aliceProfile, aliceFarm, products.get("Avocados"),
                    "Hass Avocados - Ready to Ripen", 450, "https://placehold.co/600x400?text=Avocado",
                    new BigDecimal("10"), new BigDecimal("1200"), new BigDecimal("100"), admin.getId(),
                    tier("10", "99", "420"), tier("100", null, "380"));
            potatoListing = createListing(ericProfile, ericFarm, products.get("Irish Potatoes"),
                    "Kinigi Irish Potatoes - Grade A", 950, "https://placehold.co/600x400?text=Potatoes",
                    new BigDecimal("25"), new BigDecimal("1500"), new BigDecimal("100"), admin.getId(),
                    tier("25", "99", "900"), tier("100", null, "820"));
            createListing(ericProfile, ericFarm, products.get("Maize"),
                    "Dried Maize Grain - Grade B", 780, "https://placehold.co/600x400?text=Maize",
                    new BigDecimal("50"), new BigDecimal("2000"), new BigDecimal("150"), admin.getId(),
                    tier("50", "199", "740"), tier("200", null, "690"));
            createListing(ericProfile, ericFarm, products.get("Coffee Beans"),
                    "Green Arabica Coffee Beans", 6800, "https://placehold.co/600x400?text=Coffee",
                    new BigDecimal("10"), new BigDecimal("600"), new BigDecimal("50"), admin.getId(),
                    tier("10", "49", "6500"), tier("50", null, "6200"));
        }

        return new SeedContext(buyer.getId(),
                tomatoListing == null ? null : tomatoListing.getPublicId(),
                potatoListing == null ? null : potatoListing.getPublicId(),
                farmerEric.getId(), ericProfile.getPublicId());
    }

    @Transactional
    public void seedSampleOrder(SeedContext context) {
        if (context.tomatoListingId() == null || context.potatoListingId() == null) {
            return;
        }
        cartService.addItem(context.buyerUserId(),
                new AddCartItemRequest(context.tomatoListingId(), new BigDecimal("120")));
        cartService.addItem(context.buyerUserId(),
                new AddCartItemRequest(context.potatoListingId(), new BigDecimal("60")));
        OrderDetailResponse order = orderService.checkout(context.buyerUserId(), new CheckoutRequest(
                "Diane Mukamana", "+250788000004", "KN 5 Rd, Plot 12, Remera", "Gasabo",
                "Demo order created by the data seeder", UUID.randomUUID()));
        SupplierOrderSummaryResponse supplierOrder = order.supplierOrders().stream()
                .filter(summary -> summary.farmerId().equals(context.farmerPublicId()))
                .findFirst()
                .orElse(null);
        if (supplierOrder != null) {
            orderService.confirm(context.farmerUserId(), supplierOrder.id(),
                    "Confirmed automatically by the demo seeder");
        }
        log.info("Seeded demo order {} ({} supplier orders)", order.orderNumber(),
                order.supplierOrders().size());
    }

    private User createUser(String email, String rawPassword, String firstName, String lastName,
                            String phone, Role role) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setPhone(phone);
        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerified(true);
        user.addRole(role);
        return userRepository.save(user);
    }

    private FarmerProfile createFarmer(User user, String businessName, String nationalId,
                                       String bio, String district, User admin) {
        FarmerProfile profile = new FarmerProfile();
        profile.setUser(user);
        profile.setBusinessName(businessName);
        profile.setNationalId(nationalId);
        profile.setBio(bio);
        profile.setDistrict(district);
        profile.setVerificationStatus(FarmerVerificationStatus.APPROVED);
        profile.setApprovedBy(admin);
        profile.setApprovedAt(Instant.now());
        return farmerProfileRepository.save(profile);
    }

    private Farm createFarm(FarmerProfile farmer, String name, String description, String address,
                            String district, String sector, BigDecimal latitude, BigDecimal longitude,
                            BigDecimal size, OwnershipType ownershipType) {
        Farm farm = new Farm();
        farm.setFarmer(farmer);
        farm.setName(name);
        farm.setDescription(description);
        farm.setAddressLine(address);
        farm.setDistrict(district);
        farm.setSector(sector);
        farm.setLatitude(latitude);
        farm.setLongitude(longitude);
        farm.setSizeHectares(size);
        farm.setOwnershipType(ownershipType);
        return farmRepository.save(farm);
    }

    private void seedFarmCrops(Farm farm, String... cropNames) {
        Map<String, Crop> crops = new HashMap<>();
        for (Crop crop : cropRepository.findAllByOrderByNameAsc()) {
            crops.put(crop.getName(), crop);
        }
        int index = 0;
        for (String cropName : cropNames) {
            Crop crop = crops.get(cropName);
            if (crop == null) {
                continue;
            }
            FarmCrop farmCrop = new FarmCrop();
            farmCrop.setFarm(farm);
            farmCrop.setCrop(crop);
            farmCrop.setPlantedAreaHectares(new BigDecimal("1.20"));
            farmCrop.setPlantingDate(LocalDate.now().minusMonths(3).plusWeeks(index));
            farmCrop.setExpectedHarvestDate(LocalDate.now().plusWeeks(2L + index));
            farmCrop.setStatus(FarmCropStatus.GROWING);
            farmCrop.setNotes("Demo crop plan");
            farmCropRepository.save(farmCrop);
            index++;
        }
    }

    private Map<String, Product> seedProducts() {
        Map<String, ProductGrade> grades = new HashMap<>();
        for (ProductGrade grade : gradeRepository.findAllByOrderBySortOrderAsc()) {
            grades.put(grade.getCode(), grade);
        }
        Map<String, MeasurementUnit> units = new HashMap<>();
        for (MeasurementUnit unit : unitRepository.findAllByActiveTrueOrderByIdAsc()) {
            units.put(unit.getCode(), unit);
        }
        Map<String, Product> products = new HashMap<>();
        products.put("Tomatoes", createProduct("Tomatoes", "Tomatoes", units.get("KG"),
                grades.get("GRADE_A"), true, "Fresh vine-ripened tomatoes."));
        products.put("Irish Potatoes", createProduct("Irish Potatoes", "Irish Potatoes", units.get("KG"),
                grades.get("GRADE_A"), false, "Firm Irish potatoes suitable for retail and processing."));
        products.put("Maize", createProduct("Maize", "Maize", units.get("KG"),
                grades.get("GRADE_B"), false, "Dried yellow maize grain."));
        products.put("Beans", createProduct("Beans", "Beans", units.get("KG"),
                grades.get("GRADE_A"), false, "Dry red beans."));
        products.put("Avocados", createProduct("Avocados", "Avocados", units.get("PIECE"),
                grades.get("GRADE_A"), true, "Hass avocados."));
        products.put("Coffee Beans", createProduct("Coffee Beans", "Coffee", units.get("KG"),
                grades.get("GRADE_A"), true, "Green arabica coffee beans."));
        products.put("Leafy Greens", createProduct("Leafy Greens", "Leafy Greens", units.get("BUNCH"),
                grades.get("GRADE_B"), true, "Fresh leafy greens."));
        products.put("Milk", createProduct("Milk", "Milk", units.get("LITRE"),
                grades.get("GRADE_A"), false, "Fresh cow milk."));
        return products;
    }

    private Product createProduct(String name, String categoryName, MeasurementUnit unit,
                                  ProductGrade grade, boolean organic, String description) {
        return productRepository.findByNameIgnoreCase(name).orElseGet(() -> {
            Product product = new Product();
            product.setName(name);
            product.setDescription(description);
            product.setCategory(findCategory(categoryName));
            product.setDefaultUnit(unit);
            product.setGrade(grade);
            product.setOrganic(organic);
            product.setActive(true);
            return productRepository.save(product);
        });
    }

    private ProductCategory findCategory(String name) {
        for (ProductCategory root : categoryRepository.findByParentIsNullOrderByNameAsc()) {
            if (root.getName().equalsIgnoreCase(name)) {
                return root;
            }
            for (ProductCategory child : categoryRepository.findByParentIdOrderByNameAsc(root.getId())) {
                if (child.getName().equalsIgnoreCase(name)) {
                    return child;
                }
            }
        }
        throw new IllegalStateException("Category not found: " + name);
    }

    private ProductListing createListing(FarmerProfile farmer, Farm farm, Product product, String title,
                                         int basePrice, String imageUrl, BigDecimal minOrder,
                                         BigDecimal quantity, BigDecimal threshold, Long adminId,
                                         TierSpec... tiers) {
        ProductListing listing = new ProductListing();
        listing.setProduct(product);
        listing.setFarmer(farmer);
        listing.setFarm(farm);
        listing.setTitle(title);
        listing.setDescription(product.getDescription());
        listing.setImageUrl(imageUrl);
        listing.setUnit(product.getDefaultUnit());
        listing.setMinOrderQuantity(minOrder);
        listing.setMaxOrderQuantity(null);
        listing.setBasePrice(BigDecimal.valueOf(basePrice));
        listing.setCurrency(finance.currency());
        listing.setHarvestDate(LocalDate.now().minusDays(2));
        listing.setExpiryDate(LocalDate.now().plusDays(14));
        listing.setStatus(ListingStatus.APPROVED);
        listing.setFeatured(false);
        listing.setPublishedAt(Instant.now());
        for (TierSpec tier : tiers) {
            ListingPriceTier priceTier = new ListingPriceTier();
            priceTier.setMinQuantity(new BigDecimal(tier.min()));
            priceTier.setMaxQuantity(tier.max() == null ? null : new BigDecimal(tier.max()));
            priceTier.setUnitPrice(new BigDecimal(tier.price()));
            listing.addPriceTier(priceTier);
        }
        listingRepository.save(listing);
        inventoryService.initialize(listing, quantity, threshold, adminId);
        priceHistoryRepository.save(new PriceHistory(listing, listing.getBasePrice(),
                userRepository.getReferenceById(adminId)));
        return listing;
    }

    private TierSpec tier(String min, String max, String price) {
        return new TierSpec(min, max, price);
    }

    public record SeedContext(Long buyerUserId, UUID tomatoListingId, UUID potatoListingId,
                              Long farmerUserId, UUID farmerPublicId) {
    }

    private record TierSpec(String min, String max, String price) {
    }
}

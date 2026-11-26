package com.farmtomarket.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.MethodOrderer.OrderAnnotation;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.farmtomarket.common.enums.ListingStatus;
import com.farmtomarket.inventory.entity.Inventory;
import com.farmtomarket.inventory.repository.InventoryRepository;
import com.farmtomarket.listing.entity.ProductListing;
import com.farmtomarket.listing.repository.ProductListingRepository;

/**
 * End-to-end checks against PostgreSQL. The test profile runs the demo seeder on a fresh
 * farmtomarket_test database, so auth, marketplace and multi-seller data are available.
 * Run with: mvn test -Dit.db=true
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "it.db", matches = "true")
@TestMethodOrder(OrderAnnotation.class)
class FarmToMarketIntegrationTest {

    private static final String BUYER = "buyer@farmtomarket.rw";
    private static final String BUYER_PASSWORD = "Buyer@12345";
    private static final String FARMER = "alice@farmtomarket.rw";
    private static final String FARMER_PASSWORD = "Farmer@12345";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ProductListingRepository listingRepository;
    @Autowired
    private InventoryRepository inventoryRepository;

    @Test
    @Order(1)
    void marketplaceIsPubliclyBrowsable() throws Exception {
        mockMvc.perform(get("/api/v1/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalElements").value(org.hamcrest.Matchers.greaterThanOrEqualTo(6)));
    }

    @Test
    @Order(2)
    void protectedEndpointsEnforceAuthenticationAndRoles() throws Exception {
        mockMvc.perform(get("/api/v1/orders"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));

        String buyerToken = login(BUYER, BUYER_PASSWORD);
        mockMvc.perform(get("/api/v1/orders").header("Authorization", bearer(buyerToken)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/farmer/orders").header("Authorization", bearer(buyerToken)))
                .andExpect(status().isForbidden());

        String farmerToken = login(FARMER, FARMER_PASSWORD);
        ProductListing listing = tomatoListing();
        mockMvc.perform(patch("/api/v1/listings/{id}/moderation", listing.getPublicId())
                        .header("Authorization", bearer(farmerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":true}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(3)
    void refreshTokensRotateAndRejectReuse() throws Exception {
        JsonNode login = loginJson(BUYER, BUYER_PASSWORD);
        String refreshToken = login.path("data").path("refreshToken").asText();

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", refreshToken))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", refreshToken))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(4)
    void buyerChecksOutAndFarmerFulfilsThroughDelivery() throws Exception {
        String buyerToken = login(BUYER, BUYER_PASSWORD);
        ProductListing listing = tomatoListing();
        UUID listingId = listing.getPublicId();
        BigDecimal stockBefore = inventoryRepository.findByListingId(listing.getId())
                .map(Inventory::getQuantityOnHand)
                .orElseThrow();

        mockMvc.perform(delete("/api/v1/cart").header("Authorization", bearer(buyerToken)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/cart/items")
                        .header("Authorization", bearer(buyerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "listingId", listingId,
                                "quantity", new BigDecimal("20")))))
                .andExpect(status().isOk());

        MvcResult checkout = mockMvc.perform(post("/api/v1/orders/checkout")
                        .header("Authorization", bearer(buyerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "deliveryRecipient", "Integration Buyer",
                                "deliveryPhone", "+250788000004",
                                "deliveryAddress", "KG 7 Ave, Kigali",
                                "deliveryDistrict", "Gasabo",
                                "idempotencyKey", UUID.randomUUID().toString()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.supplierOrders.length()").value(1))
                .andReturn();

        JsonNode order = objectMapper.readTree(checkout.getResponse().getContentAsString()).path("data");
        String orderId = order.path("id").asText();
        String supplierOrderId = order.path("supplierOrders").get(0).path("id").asText();

        String farmerToken = login(FARMER, FARMER_PASSWORD);
        performFarmerAction(farmerToken, supplierOrderId, "confirm", "{\"note\":\"Confirmed in test\"}")
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));
        performFarmerAction(farmerToken, supplierOrderId, "prepare", "{}")
                .andExpect(jsonPath("$.data.status").value("PREPARING"));
        performFarmerAction(farmerToken, supplierOrderId, "ship",
                "{\"logisticsProvider\":\"Demo Logistics\",\"driverName\":\"Jean\",\"driverPhone\":\"+250788111222\"}")
                .andExpect(jsonPath("$.data.status").value("SHIPPED"))
                .andExpect(jsonPath("$.data.shipment.trackingNumber").isNotEmpty());
        performFarmerAction(farmerToken, supplierOrderId, "deliver", "{}")
                .andExpect(jsonPath("$.data.status").value("DELIVERED"));

        mockMvc.perform(get("/api/v1/orders/{id}", orderId).header("Authorization", bearer(buyerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        BigDecimal stockAfter = inventoryRepository.findByListingId(listing.getId())
                .map(Inventory::getQuantityOnHand)
                .orElseThrow();
        assertEquals(0, stockBefore.subtract(new BigDecimal("20")).compareTo(stockAfter));
    }

    @Test
    @Order(5)
    void ownershipRulesBlockCrossAccountAccess() throws Exception {
        String farmerToken = login(FARMER, FARMER_PASSWORD);
        ProductListing listing = tomatoListing();

        mockMvc.perform(get("/api/v1/inventory/{id}", listing.getPublicId())
                        .header("Authorization", bearer(farmerToken)))
                .andExpect(status().isOk());

        String otherFarmerToken = login("eric@farmtomarket.rw", "Farmer@12345");
        mockMvc.perform(get("/api/v1/inventory/{id}", listing.getPublicId())
                        .header("Authorization", bearer(otherFarmerToken)))
                .andExpect(status().isForbidden());
    }

    private org.springframework.test.web.servlet.ResultActions performFarmerAction(
            String token, String supplierOrderId, String action, String body) throws Exception {
        return mockMvc.perform(post("/api/v1/farmer/orders/{id}/" + action, supplierOrderId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
    }

    private ProductListing tomatoListing() {
        return listingRepository.findAll().stream()
                .filter(listing -> listing.getTitle().startsWith("Vine-Ripened"))
                .filter(listing -> listing.getStatus() == ListingStatus.APPROVED)
                .findFirst()
                .orElseThrow();
    }

    private String login(String email, String password) throws Exception {
        return loginJson(email, password).path("data").path("accessToken").asText();
    }

    private JsonNode loginJson(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}

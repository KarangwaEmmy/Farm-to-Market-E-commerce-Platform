package com.farmtomarket.listing.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import com.farmtomarket.common.entity.BaseEntity;
import com.farmtomarket.common.enums.ListingStatus;
import com.farmtomarket.farm.entity.Farm;
import com.farmtomarket.farmer.entity.FarmerProfile;
import com.farmtomarket.product.entity.MeasurementUnit;
import com.farmtomarket.product.entity.Product;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "product_listings")
public class ProductListing extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "farmer_id", nullable = false)
    private FarmerProfile farmer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "farm_id", nullable = false)
    private Farm farm;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 2000)
    private String description;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "unit_id", nullable = false)
    private MeasurementUnit unit;

    @Column(name = "min_order_quantity", nullable = false, precision = 12, scale = 3)
    private BigDecimal minOrderQuantity = BigDecimal.ONE;

    @Column(name = "max_order_quantity", precision = 12, scale = 3)
    private BigDecimal maxOrderQuantity;

    @Column(name = "base_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal basePrice;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 3)
    private String currency = "RWF";

    @Column(name = "harvest_date")
    private LocalDate harvestDate;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ListingStatus status = ListingStatus.DRAFT;

    @Column(name = "moderation_note", length = 255)
    private String moderationNote;

    @Column(nullable = false)
    private boolean featured = false;

    @Column(name = "sold_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal soldQuantity = BigDecimal.ZERO;

    @Column(name = "published_at")
    private Instant publishedAt;

    @OneToMany(mappedBy = "listing", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("minQuantity ASC")
    private List<ListingPriceTier> priceTiers = new ArrayList<>();

    public void addPriceTier(ListingPriceTier tier) {
        tier.setListing(this);
        priceTiers.add(tier);
    }
}

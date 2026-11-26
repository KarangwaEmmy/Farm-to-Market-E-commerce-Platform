package com.farmtomarket.farm.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import com.farmtomarket.common.entity.BaseEntity;
import com.farmtomarket.common.enums.OwnershipType;
import com.farmtomarket.farmer.entity.FarmerProfile;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "farms")
public class Farm extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "farmer_id", nullable = false)
    private FarmerProfile farmer;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 2000)
    private String description;

    @Column(name = "address_line", length = 200)
    private String addressLine;

    @Column(nullable = false, length = 80)
    private String district;

    @Column(length = 80)
    private String sector;

    @Column(precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "size_hectares", nullable = false, precision = 12, scale = 2)
    private BigDecimal sizeHectares;

    @Enumerated(EnumType.STRING)
    @Column(name = "ownership_type", nullable = false, length = 20)
    private OwnershipType ownershipType = OwnershipType.OWNED;
}

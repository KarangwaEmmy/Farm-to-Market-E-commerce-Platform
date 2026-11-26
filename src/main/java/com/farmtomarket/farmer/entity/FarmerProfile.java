package com.farmtomarket.farmer.entity;

import java.time.Instant;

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
import com.farmtomarket.common.enums.FarmerVerificationStatus;
import com.farmtomarket.user.entity.User;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "farmer_profiles")
public class FarmerProfile extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "business_name", nullable = false, length = 150)
    private String businessName;

    @Column(name = "national_id", length = 40)
    private String nationalId;

    @Column(length = 2000)
    private String bio;

    @Column(length = 80)
    private String district;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 20)
    private FarmerVerificationStatus verificationStatus = FarmerVerificationStatus.PENDING;

    @Column(name = "rejection_reason", length = 255)
    private String rejectionReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by")
    private User approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;
}

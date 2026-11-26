package com.farmtomarket.buyer.entity;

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
import com.farmtomarket.common.enums.BuyerType;
import com.farmtomarket.user.entity.User;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "buyer_profiles")
public class BuyerProfile extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "business_name", length = 150)
    private String businessName;

    @Enumerated(EnumType.STRING)
    @Column(name = "buyer_type", nullable = false, length = 30)
    private BuyerType buyerType = BuyerType.HOUSEHOLD;

    @Column(name = "tin_number", length = 40)
    private String tinNumber;
}

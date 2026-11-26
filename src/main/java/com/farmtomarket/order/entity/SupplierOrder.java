package com.farmtomarket.order.entity;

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
import com.farmtomarket.common.enums.SupplierOrderStatus;
import com.farmtomarket.farmer.entity.FarmerProfile;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "supplier_orders")
public class SupplierOrder extends BaseEntity {

    @Column(name = "supplier_order_number", nullable = false, unique = true, length = 40)
    private String supplierOrderNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "farmer_id", nullable = false)
    private FarmerProfile farmer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SupplierOrderStatus status = SupplierOrderStatus.PENDING_CONFIRMATION;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "rejection_reason", length = 255)
    private String rejectionReason;
}

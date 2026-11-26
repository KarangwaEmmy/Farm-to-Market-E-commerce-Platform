package com.farmtomarket.common.enums;

public enum SupplierOrderStatus {
    PENDING_CONFIRMATION,
    CONFIRMED,
    PREPARING,
    SHIPPED,
    DELIVERED,
    REJECTED,
    CANCELLED;

    public boolean isTerminal() {
        return this == DELIVERED || this == REJECTED || this == CANCELLED;
    }

    public boolean isActive() {
        return this == CONFIRMED || this == PREPARING || this == SHIPPED;
    }
}

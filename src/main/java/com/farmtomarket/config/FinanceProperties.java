package com.farmtomarket.config;

import java.math.BigDecimal;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.finance")
public record FinanceProperties(
        String currency,
        BigDecimal deliveryFee,
        BigDecimal freeDeliveryThreshold,
        double vatRate,
        double commissionRate
) {
}

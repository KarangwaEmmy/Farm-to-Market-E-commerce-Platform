package com.farmtomarket.report.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SalesPointResponse(LocalDate date, BigDecimal sales, long orders) {
}

package com.ethiopiaone.integration.domain.model;
import java.math.BigDecimal;

public record ServiceDetails(
        String businessName,
        String businessType,
        String businessAddress,
        String businessCategory,
        BigDecimal estimatedCapital,
        Integer numberOfEmployees
) {}
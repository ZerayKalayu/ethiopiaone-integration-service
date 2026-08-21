package com.ethiopiaone.integration.infrastructure.web.dto.serviceapplication;

import java.math.BigDecimal;

public record ServiceDetailsDto(
        String businessName,
        String businessType,
        String businessAddress,
        String businessCategory,
        BigDecimal estimatedCapital,
        Integer numberOfEmployees
) {}

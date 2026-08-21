// infrastructure/feign/dto/ServiceCatalogResponse.java
package com.ethiopiaone.integration.infrastructure.feign.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record ServiceCatalogResponse(
        UUID id,
        String name,
        String description,
        String status,          // "ACTIVE", "INACTIVE", "DISABLED"
        BigDecimal fee,
        int processingDays,
        String categoryName,
        String officeName,
        String organizationName
) {}
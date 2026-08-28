package com.ethiopiaone.integration.infrastructure.web.dto.service;

public record ServiceTypeReferenceResponse(
        String serviceCategory,
        String serviceType,
        String label,
        Integer sortOrder
) {
}

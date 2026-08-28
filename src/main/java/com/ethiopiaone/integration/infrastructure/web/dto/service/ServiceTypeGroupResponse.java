package com.ethiopiaone.integration.infrastructure.web.dto.service;

import java.util.List;

public record ServiceTypeGroupResponse(
        String serviceCategory,
        List<ServiceTypeReferenceResponse> types
) {
}

// infrastructure/feign/dto/ServiceOfficeResponse.java
package com.ethiopiaone.integration.infrastructure.feign.dto;

import java.util.UUID;

public record ServiceOfficeResponse(
        UUID id,
        String name,
        String address,
        String region,
        String city,
        String phoneNumber,
        String email,
        String workingHours
) {}
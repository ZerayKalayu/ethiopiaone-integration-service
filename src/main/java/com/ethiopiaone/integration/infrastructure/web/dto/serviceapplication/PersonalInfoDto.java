// infrastructure/web/dto/serviceapplication/PersonalInfoDto.java
package com.ethiopiaone.integration.infrastructure.web.dto.serviceapplication;

public record PersonalInfoDto(
        String fullName,
        String nationalId,
        String phoneNumber,
        String email,
        String region,
        String city,
        String subcity,
        String tinNumber
) {}
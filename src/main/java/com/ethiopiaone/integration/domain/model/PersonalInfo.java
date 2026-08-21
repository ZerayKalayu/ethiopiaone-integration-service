// domain/model/PersonalInfo.java
package com.ethiopiaone.integration.domain.model;

public record PersonalInfo(
        String fullName,
        String nationalId,
        String phoneNumber,
        String email,
        String region,
        String city,
        String subcity,
        String tinNumber
) {}
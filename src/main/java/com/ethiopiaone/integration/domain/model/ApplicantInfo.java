// domain/model/ApplicantInfo.java
package com.ethiopiaone.integration.domain.model;

public record ApplicantInfo(
        String fullName,
        String fatherName,
        String grandfatherName,
        String dateOfBirth,
        String gender,
        String nationality,
        String phoneNumber,
        String email,
        String region,
        String zone,
        String woreda,
        String kebele,
        String houseNumber
) {}
package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

public record ApplicantInfoResponse(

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
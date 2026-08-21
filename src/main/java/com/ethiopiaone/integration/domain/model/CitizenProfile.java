// domain/model/CitizenProfile.java
package com.ethiopiaone.integration.domain.model;

import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CitizenProfile {

    private UUID id;
    private String keycloakUserId;   // links to Keycloak 'sub' claim
    private String fullName;
    private String nationalId;       // Ethiopian national ID
    private String phoneNumber;
    private String email;
    private String region;
    private String city;
    private String subcity;
    private LocalDate dateOfBirth;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static CitizenProfile create(
            String keycloakUserId,
            String fullName,
            String nationalId,
            String phoneNumber,
            String email,
            String region,
            String city,
            String subcity,
            LocalDate dateOfBirth
    ) {
        return CitizenProfile.builder()
                .id(UUID.randomUUID())
                .keycloakUserId(keycloakUserId)
                .fullName(fullName)
                .nationalId(nationalId)
                .phoneNumber(phoneNumber)
                .email(email)
                .region(region)
                .city(city)
                .subcity(subcity)
                .dateOfBirth(dateOfBirth)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    public CitizenProfile update(
            String fullName,
            String phoneNumber,
            String region,
            String city,
            String subcity
    ) {
        return CitizenProfile.builder()
                .id(this.id)
                .keycloakUserId(this.keycloakUserId)
                .fullName(fullName)
                .nationalId(this.nationalId)
                .phoneNumber(phoneNumber)
                .email(this.email)
                .region(region)
                .city(city)
                .subcity(subcity)
                .dateOfBirth(this.dateOfBirth)
                .createdAt(this.createdAt)
                .updatedAt(LocalDateTime.now())
                .build();
    }
}
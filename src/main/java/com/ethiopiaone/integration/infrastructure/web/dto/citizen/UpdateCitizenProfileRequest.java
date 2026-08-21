// infrastructure/web/dto/citizen/UpdateCitizenProfileRequest.java
package com.ethiopiaone.integration.infrastructure.web.dto.citizen;

import jakarta.validation.constraints.*;

public record UpdateCitizenProfileRequest(

        @NotBlank(message = "Full name is required")
        String fullName,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^\\+?[0-9]{9,15}$", message = "Invalid phone number format")
        String phoneNumber,

        @NotBlank(message = "Region is required")
        String region,

        @NotBlank(message = "City is required")
        String city,

        String subcity
) {}
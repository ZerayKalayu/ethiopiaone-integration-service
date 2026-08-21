// infrastructure/web/dto/citizen/CreateCitizenProfileRequest.java
package com.ethiopiaone.integration.infrastructure.web.dto.citizen;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record CreateCitizenProfileRequest(

        @NotBlank(message = "Full name is required")
        String fullName,

        @NotBlank(message = "National ID is required")
        @Size(min = 8, max = 20, message = "National ID must be between 8 and 20 characters")
        String nationalId,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^\\+?[0-9]{9,15}$", message = "Invalid phone number format")
        String phoneNumber,

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        String email,

        @NotBlank(message = "Region is required")
        String region,

        @NotBlank(message = "City is required")
        String city,

        String subcity,

        @NotNull(message = "Date of birth is required")
        @Past(message = "Date of birth must be in the past")
        LocalDate dateOfBirth
) {}
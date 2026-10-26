// infrastructure/web/dto/citizenapp/SubmitCitizenApplicationRequest.java
package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Body of {@code POST /submit}. Unknown top-level fields are tolerated so a newer frontend payload
 * can never turn submission into a 500 during binding.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SubmitCitizenApplicationRequest(

        @NotNull(message = "serviceId is required")
        UUID serviceId,

        @NotNull(message = "applicationId is required")
        UUID applicationId,

        @NotBlank(message = "serviceName is required")
        String serviceName,

        @NotBlank(message = "serviceCategory is required")
        String serviceCategory,

        String serviceType,

        ApplicantInfoDto applicantInfo,

        Map<String, Object> serviceFormData,

        List<UploadedDocumentDto> uploadedDocuments
) {}
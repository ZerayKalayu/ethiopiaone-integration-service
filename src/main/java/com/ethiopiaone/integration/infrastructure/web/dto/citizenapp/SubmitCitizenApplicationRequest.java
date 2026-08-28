// infrastructure/web/dto/citizenapp/SubmitCitizenApplicationRequest.java
package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;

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
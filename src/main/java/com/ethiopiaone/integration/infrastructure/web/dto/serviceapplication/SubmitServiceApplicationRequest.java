// infrastructure/web/dto/serviceapplication/SubmitServiceApplicationRequest.java
package com.ethiopiaone.integration.infrastructure.web.dto.serviceapplication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record SubmitServiceApplicationRequest(
        PersonalInfoDto personalInfo,
        ServiceDetailsDto serviceDetails,
        List<DocumentMetadataDto> attachedDocuments,
        String paymentReference,
        BigDecimal paymentAmount,
        LocalDateTime paymentDate,
        String paymentStatus
) {}
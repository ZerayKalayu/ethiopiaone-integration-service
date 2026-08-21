// domain/model/ServiceApplicationRequest.java
package com.ethiopiaone.integration.domain.model;

import com.ethiopiaone.integration.domain.enums.PaymentStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceApplicationRequest {

    private PersonalInfo personalInfo;
    private ServiceDetails serviceDetails;
    private List<DocumentMetadata> attachedDocuments;

    private String paymentReference;
    private BigDecimal paymentAmount;
    private LocalDateTime paymentDate;
    private PaymentStatus paymentStatus;

    public static ServiceApplicationRequest create(
            PersonalInfo personalInfo,
            ServiceDetails serviceDetails,
            List<DocumentMetadata> attachedDocuments,
            String paymentReference,
            BigDecimal paymentAmount,
            LocalDateTime paymentDate,
            PaymentStatus paymentStatus
    ) {
        return ServiceApplicationRequest.builder()
                .personalInfo(personalInfo)
                .serviceDetails(serviceDetails)
                .attachedDocuments(attachedDocuments)
                .paymentReference(paymentReference)
                .paymentAmount(paymentAmount)
                .paymentDate(paymentDate)
                .paymentStatus(paymentStatus)
                .build();
    }
}
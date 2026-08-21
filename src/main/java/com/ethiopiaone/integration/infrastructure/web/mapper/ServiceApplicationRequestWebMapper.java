package com.ethiopiaone.integration.infrastructure.web.mapper;

import com.ethiopiaone.integration.domain.enums.PaymentStatus;
import com.ethiopiaone.integration.domain.model.DocumentMetadata;
import com.ethiopiaone.integration.domain.model.PersonalInfo;
import com.ethiopiaone.integration.domain.model.ServiceApplicationRequest;
import com.ethiopiaone.integration.domain.model.ServiceDetails;
import com.ethiopiaone.integration.infrastructure.web.dto.serviceapplication.ServiceDetailsDto;
import com.ethiopiaone.integration.infrastructure.web.dto.serviceapplication.SubmitServiceApplicationRequest;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ServiceApplicationRequestWebMapper {

    public ServiceApplicationRequest toDomain(SubmitServiceApplicationRequest dto) {

        PersonalInfo personalInfo = dto.personalInfo() != null
                ? new PersonalInfo(
                dto.personalInfo().fullName(),
                dto.personalInfo().nationalId(),
                dto.personalInfo().phoneNumber(),
                dto.personalInfo().email(),
                dto.personalInfo().region(),
                dto.personalInfo().city(),
                dto.personalInfo().subcity(),
                dto.personalInfo().tinNumber()
        )
                : null;

        List<DocumentMetadata> documents = dto.attachedDocuments() != null
                ? dto.attachedDocuments().stream()
                .map(d -> new DocumentMetadata(
                        d.documentType(),
                        d.fileName(),
                        d.contentType(),
                        d.fileSizeBytes()
                ))
                .toList()
                : List.of();

        ServiceDetails serviceDetails = toDomainServiceDetails(dto.serviceDetails());

        PaymentStatus status = parsePaymentStatus(dto.paymentStatus());

        return ServiceApplicationRequest.create(
                personalInfo,
                serviceDetails,
                documents,
                dto.paymentReference(),
                dto.paymentAmount(),
                dto.paymentDate(),
                status
        );
    }

    // =========================
    // DTO → DOMAIN FIX
    // =========================
    private ServiceDetails toDomainServiceDetails(ServiceDetailsDto d) {
        if (d == null) return null;

        return new ServiceDetails(
                d.businessName(),
                d.businessType(),
                d.businessAddress(),
                d.businessCategory(),
                d.estimatedCapital(),
                d.numberOfEmployees()
        );
    }

    private PaymentStatus parsePaymentStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return PaymentStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
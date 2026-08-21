package com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper;

import com.ethiopiaone.integration.domain.model.DocumentMetadata;
import com.ethiopiaone.integration.domain.model.PersonalInfo;
import com.ethiopiaone.integration.domain.model.ServiceApplicationRequest;
import com.ethiopiaone.integration.domain.model.ServiceDetails;
import com.ethiopiaone.integration.infrastructure.persistence.entity.ServiceApplicationRequestJpaEntity;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class ServiceApplicationRequestPersistenceMapper {

    // =========================
    // TO ENTITY (DOMAIN → JPA)
    // =========================
    public ServiceApplicationRequestJpaEntity toEntity(ServiceApplicationRequest domain) {

        return ServiceApplicationRequestJpaEntity.builder()
                .internalId(UUID.randomUUID())
                .personalInfo(toPersonalInfoMap(domain.getPersonalInfo()))
                .serviceDetails(toServiceDetailsMap(domain.getServiceDetails()))
                .attachedDocuments(toDocumentsMap(domain.getAttachedDocuments()))
                .paymentReference(domain.getPaymentReference())
                .paymentAmount(domain.getPaymentAmount())
                .paymentDate(domain.getPaymentDate())
                .paymentStatus(domain.getPaymentStatus())
                .build();
    }

    // =========================
    // TO DOMAIN (JPA → DOMAIN)
    // =========================
    public ServiceApplicationRequest toDomain(ServiceApplicationRequestJpaEntity entity) {

        return ServiceApplicationRequest.builder()
                .personalInfo(toPersonalInfo(entity.getPersonalInfo()))
                .serviceDetails(toServiceDetails(entity.getServiceDetails()))
                .attachedDocuments(toDocuments(entity.getAttachedDocuments()))
                .paymentReference(entity.getPaymentReference())
                .paymentAmount(entity.getPaymentAmount())
                .paymentDate(entity.getPaymentDate())
                .paymentStatus(entity.getPaymentStatus())
                .build();
    }

    // =========================
    // PERSONAL INFO
    // =========================
    private Map<String, Object> toPersonalInfoMap(PersonalInfo p) {
        return Map.of(
                "fullName", p.fullName(),
                "nationalId", p.nationalId(),
                "phoneNumber", p.phoneNumber(),
                "email", p.email(),
                "region", p.region(),
                "city", p.city(),
                "subcity", p.subcity() != null ? p.subcity() : "",
                "tinNumber", p.tinNumber()
        );
    }

    private PersonalInfo toPersonalInfo(Map<String, Object> pi) {
        return new PersonalInfo(
                (String) pi.get("fullName"),
                (String) pi.get("nationalId"),
                (String) pi.get("phoneNumber"),
                (String) pi.get("email"),
                (String) pi.get("region"),
                (String) pi.get("city"),
                (String) pi.get("subcity"),
                (String) pi.get("tinNumber")
        );
    }

    // =========================
    // SERVICE DETAILS (FIXED)
    // =========================
    private Map<String, Object> toServiceDetailsMap(ServiceDetails sd) {
        return Map.of(
                "businessName", sd.businessName(),
                "businessType", sd.businessType(),
                "businessAddress", sd.businessAddress(),
                "businessCategory", sd.businessCategory(),
                "estimatedCapital", sd.estimatedCapital(),
                "numberOfEmployees", sd.numberOfEmployees()
        );
    }

    private ServiceDetails toServiceDetails(Map<String, Object> sd) {
        if (sd == null) return null;

        return new ServiceDetails(
                (String) sd.get("businessName"),
                (String) sd.get("businessType"),
                (String) sd.get("businessAddress"),
                (String) sd.get("businessCategory"),
                sd.get("estimatedCapital") != null
                        ? new BigDecimal(sd.get("estimatedCapital").toString())
                        : null,
                sd.get("numberOfEmployees") != null
                        ? ((Number) sd.get("numberOfEmployees")).intValue()
                        : null
        );
    }

    // =========================
    // DOCUMENTS
    // =========================
    private List<Map<String, Object>> toDocumentsMap(List<DocumentMetadata> docs) {
        return docs.stream()
                .map(d -> Map.<String, Object>of(
                        "documentType", d.documentType(),
                        "fileName", d.fileName(),
                        "contentType", d.contentType(),
                        "fileSizeBytes", d.fileSizeBytes()
                ))
                .toList();
    }

    private List<DocumentMetadata> toDocuments(List<Map<String, Object>> docs) {
        return docs.stream()
                .map(d -> new DocumentMetadata(
                        (String) d.get("documentType"),
                        (String) d.get("fileName"),
                        (String) d.get("contentType"),
                        ((Number) d.get("fileSizeBytes")).longValue()
                ))
                .toList();
    }
}
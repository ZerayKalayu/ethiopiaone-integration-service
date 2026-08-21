// domain/model/ServiceRequest.java
package com.ethiopiaone.integration.domain.model;

import com.ethiopiaone.integration.domain.enums.RequestStatus;
import lombok.*;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceRequest {

    private UUID id;
    private UUID citizenProfileId;
    private UUID serviceId;              // logical ref to service-catalog
    private UUID serviceIntegrationId;
    private String referenceNumber;      // e.g. "ETH-2025-00142"
    private RequestStatus status;
    private Map<String, Object> submissionPayload;
    private Map<String, Object> agencyResponse;
    private String rejectionReason;
    private LocalDateTime submittedAt;
    private LocalDateTime resolvedAt;
    private LocalDateTime estimatedCompletionDate;

    public static ServiceRequest create(
            UUID citizenProfileId,
            UUID serviceId,
            UUID serviceIntegrationId,
            Map<String, Object> submissionPayload
    ) {
        return ServiceRequest.builder()
                .id(UUID.randomUUID())
                .citizenProfileId(citizenProfileId)
                .serviceId(serviceId)
                .serviceIntegrationId(serviceIntegrationId)
                .referenceNumber(generateReferenceNumber())
                .status(RequestStatus.SUBMITTED)
                .submissionPayload(submissionPayload)
                .submittedAt(LocalDateTime.now())
                .build();
    }

    public ServiceRequest transitionTo(RequestStatus newStatus) {
        return ServiceRequest.builder()
                .id(this.id)
                .citizenProfileId(this.citizenProfileId)
                .serviceId(this.serviceId)
                .serviceIntegrationId(this.serviceIntegrationId)
                .referenceNumber(this.referenceNumber)
                .status(newStatus)
                .submissionPayload(this.submissionPayload)
                .agencyResponse(this.agencyResponse)
                .rejectionReason(this.rejectionReason)
                .submittedAt(this.submittedAt)
                .resolvedAt(isTerminal(newStatus) ? LocalDateTime.now() : this.resolvedAt)
                .estimatedCompletionDate(this.estimatedCompletionDate)
                .build();
    }

    public ServiceRequest withAgencyResponse(
            Map<String, Object> agencyResponse,
            RequestStatus newStatus,
            LocalDateTime estimatedCompletionDate
    ) {
        return ServiceRequest.builder()
                .id(this.id)
                .citizenProfileId(this.citizenProfileId)
                .serviceId(this.serviceId)
                .serviceIntegrationId(this.serviceIntegrationId)
                .referenceNumber(this.referenceNumber)
                .status(newStatus)
                .submissionPayload(this.submissionPayload)
                .agencyResponse(agencyResponse)
                .rejectionReason(this.rejectionReason)
                .submittedAt(this.submittedAt)
                .resolvedAt(isTerminal(newStatus) ? LocalDateTime.now() : this.resolvedAt)
                .estimatedCompletionDate(estimatedCompletionDate)
                .build();
    }

    public ServiceRequest reject(String reason) {
        return ServiceRequest.builder()
                .id(this.id)
                .citizenProfileId(this.citizenProfileId)
                .serviceId(this.serviceId)
                .serviceIntegrationId(this.serviceIntegrationId)
                .referenceNumber(this.referenceNumber)
                .status(RequestStatus.REJECTED)
                .submissionPayload(this.submissionPayload)
                .agencyResponse(this.agencyResponse)
                .rejectionReason(reason)
                .submittedAt(this.submittedAt)
                .resolvedAt(LocalDateTime.now())
                .estimatedCompletionDate(this.estimatedCompletionDate)
                .build();
    }

    private static boolean isTerminal(RequestStatus status) {
        return status == RequestStatus.APPROVED
                || status == RequestStatus.REJECTED
                || status == RequestStatus.COMPLETED
                || status == RequestStatus.CANCELLED
                || status == RequestStatus.FAILED;
    }

    private static String generateReferenceNumber() {
        int year = LocalDateTime.now().getYear();
        String suffix = String.valueOf(System.currentTimeMillis()).substring(8);
        return "ETH-" + year + "-" + suffix;
    }
}
// application/service/ForwardRequestService.java
package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.application.port.out.*;
import com.ethiopiaone.integration.domain.enums.RequestStatus;
import com.ethiopiaone.integration.domain.event.ServiceRequestStatusChangedEvent;
import com.ethiopiaone.integration.domain.model.RequestStatusHistory;
import com.ethiopiaone.integration.domain.model.ServiceIntegration;
import com.ethiopiaone.integration.domain.model.ServiceRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class ForwardRequestService {

    private final ServiceRequestRepository requestRepository;
    private final RequestStatusHistoryRepository historyRepository;
    private final IntegrationEventPublisher eventPublisher;
    private final AgencyAdapter agencyAdapter;         // resolved by factory

    @Async
    @Transactional
    public void forward(ServiceRequest request, ServiceIntegration integration) {
        log.info("Forwarding request ref={} to agency={}",
                request.getReferenceNumber(), integration.getId());

        // 1. Transition to FORWARDED
        ServiceRequest forwarded = transitionAndPersist(
                request,
                RequestStatus.SUBMITTED,
                RequestStatus.FORWARDED,
                "SYSTEM",
                "Forwarded to agency: " + integration.getId()
        );

        try {
            // 2. Call agency adapter (simulated or real)
            AgencyAdapter.AgencyResponse agencyResponse =
                    agencyAdapter.forward(forwarded, integration);

            if (agencyResponse.success()) {
                // 3a. Auto-approve path (simulation: AUTO_APPROVE)
                ServiceRequest responded = forwarded.withAgencyResponse(
                        agencyResponse.responsePayload(),
                        RequestStatus.APPROVED,
                        agencyResponse.estimatedCompletionDate()
                );
                ServiceRequest saved = requestRepository.save(responded);

                historyRepository.save(RequestStatusHistory.record(
                        saved.getId(),
                        RequestStatus.FORWARDED,
                        RequestStatus.APPROVED,
                        "SYSTEM",
                        "Agency auto-approved: " + agencyResponse.externalReferenceId()
                ));

                publishStatusChange(saved, RequestStatus.FORWARDED,
                        RequestStatus.APPROVED, "Agency approved");

            } else if (agencyResponse.failureReason() != null
                    && agencyResponse.responsePayload() == null) {
                // 3b. Auto-reject path (simulation: AUTO_REJECT)
                ServiceRequest rejected = forwarded.reject(agencyResponse.failureReason());
                ServiceRequest saved = requestRepository.save(rejected);

                historyRepository.save(RequestStatusHistory.record(
                        saved.getId(),
                        RequestStatus.FORWARDED,
                        RequestStatus.REJECTED,
                        "SYSTEM",
                        agencyResponse.failureReason()
                ));

                publishStatusChange(saved, RequestStatus.FORWARDED,
                        RequestStatus.REJECTED, agencyResponse.failureReason());

            } else {
                // 3c. Manual review path (simulation: MANUAL)
                transitionAndPersist(
                        forwarded,
                        RequestStatus.FORWARDED,
                        RequestStatus.UNDER_REVIEW,
                        "SYSTEM",
                        "Pending manual review by agency officer"
                );

                publishStatusChange(forwarded, RequestStatus.FORWARDED,
                        RequestStatus.UNDER_REVIEW, "Awaiting agency review");
            }

        } catch (Exception ex) {
            log.error("Agency forwarding failed for ref={}: {}",
                    request.getReferenceNumber(), ex.getMessage());

            transitionAndPersist(
                    forwarded,
                    RequestStatus.FORWARDED,
                    RequestStatus.FAILED,
                    "SYSTEM",
                    "Agency call failed: " + ex.getMessage()
            );

            publishStatusChange(forwarded, RequestStatus.FORWARDED,
                    RequestStatus.FAILED, ex.getMessage());
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private ServiceRequest transitionAndPersist(
            ServiceRequest request,
            RequestStatus from,
            RequestStatus to,
            String actor,
            String note
    ) {
        ServiceRequest transitioned = request.transitionTo(to);
        ServiceRequest saved = requestRepository.save(transitioned);

        historyRepository.save(RequestStatusHistory.record(
                saved.getId(), from, to, actor, note
        ));

        return saved;
    }

    private void publishStatusChange(ServiceRequest request,
                                     RequestStatus from,
                                     RequestStatus to,
                                     String note) {
        eventPublisher.publishStatusChanged(new ServiceRequestStatusChangedEvent(
                request.getId(),
                request.getReferenceNumber(),
                from,
                to,
                LocalDateTime.now().toString(),
                note
        ));
    }
}
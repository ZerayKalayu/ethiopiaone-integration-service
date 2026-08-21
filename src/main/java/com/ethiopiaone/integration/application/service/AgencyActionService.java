// application/service/AgencyActionService.java
package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.application.port.in.agency.*;
import com.ethiopiaone.integration.application.port.out.*;
import com.ethiopiaone.integration.domain.enums.RequestStatus;
import com.ethiopiaone.integration.domain.event.ServiceRequestStatusChangedEvent;
import com.ethiopiaone.integration.domain.exception.ServiceRequestNotFoundException;
import com.ethiopiaone.integration.domain.model.RequestStatusHistory;
import com.ethiopiaone.integration.domain.model.ServiceRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AgencyActionService implements
        ReviewServiceRequestUseCase,
        ApproveServiceRequestUseCase,
        RejectServiceRequestUseCase {

    private final ServiceRequestRepository requestRepository;
    private final RequestStatusHistoryRepository historyRepository;
    private final IntegrationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public List<ServiceRequest> listPendingReview() {
        return requestRepository.findByStatus(RequestStatus.UNDER_REVIEW);
    }

    @Override
    @Transactional(readOnly = true)
    public ServiceRequest getForReview(UUID requestId) {
        return requestRepository.findById(requestId)
                .orElseThrow(() -> new ServiceRequestNotFoundException(
                        "Request not found: " + requestId
                ));
    }

    @Override
    @Transactional
    public ServiceRequest approve(ApproveServiceRequestUseCase.Command command) {
        log.info("Approving request id={} by officer={}",
                command.requestId(), command.officerKeycloakUserId());

        ServiceRequest request = requestRepository.findById(command.requestId())
                .orElseThrow(() -> new ServiceRequestNotFoundException(
                        "Request not found: " + command.requestId()
                ));

        guardMustBeUnderReview(request);

        ServiceRequest approved = request.withAgencyResponse(
                command.agencyResponse(),
                RequestStatus.APPROVED,
                command.estimatedCompletionDate()
        );
        ServiceRequest saved = requestRepository.save(approved);

        recordHistory(
                saved.getId(),
                RequestStatus.UNDER_REVIEW,
                RequestStatus.APPROVED,
                command.officerKeycloakUserId(),
                command.note()
        );

        publishStatusChange(saved, RequestStatus.UNDER_REVIEW,
                RequestStatus.APPROVED, command.note());

        return saved;
    }

    @Override
    @Transactional
    public ServiceRequest reject(RejectServiceRequestUseCase.Command command) {
        log.info("Rejecting request id={} by officer={}",
                command.requestId(), command.officerKeycloakUserId());

        ServiceRequest request = requestRepository.findById(command.requestId())
                .orElseThrow(() -> new ServiceRequestNotFoundException(
                        "Request not found: " + command.requestId()
                ));

        guardMustBeUnderReview(request);

        ServiceRequest rejected = request.reject(command.rejectionReason());
        ServiceRequest saved = requestRepository.save(rejected);

        recordHistory(
                saved.getId(),
                RequestStatus.UNDER_REVIEW,
                RequestStatus.REJECTED,
                command.officerKeycloakUserId(),
                command.rejectionReason()
        );

        publishStatusChange(saved, RequestStatus.UNDER_REVIEW,
                RequestStatus.REJECTED, command.rejectionReason());

        return saved;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void guardMustBeUnderReview(ServiceRequest request) {
        if (request.getStatus() != RequestStatus.UNDER_REVIEW) {
            throw new IllegalStateException(
                    "Request " + request.getId() + " is not under review. Current applicationStatus: "
                            + request.getStatus()
            );
        }
    }

    private void recordHistory(UUID requestId, RequestStatus from,
                               RequestStatus to, String actor, String note) {
        historyRepository.save(RequestStatusHistory.record(
                requestId, from, to, actor, note
        ));
    }

    private void publishStatusChange(ServiceRequest request,
                                     RequestStatus from, RequestStatus to, String note) {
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
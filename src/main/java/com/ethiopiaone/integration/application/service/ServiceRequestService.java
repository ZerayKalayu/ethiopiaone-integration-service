// application/service/ServiceRequestService.java
package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.application.port.in.request.*;
import com.ethiopiaone.integration.application.port.out.*;
import com.ethiopiaone.integration.domain.enums.RequestStatus;
import com.ethiopiaone.integration.domain.event.ServiceRequestSubmittedEvent;
import com.ethiopiaone.integration.domain.exception.*;
import com.ethiopiaone.integration.domain.model.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceRequestService implements
        SubmitServiceRequestUseCase,
        GetServiceRequestUseCase,
        ListCitizenServiceRequestsUseCase,
        CancelServiceRequestUseCase {

    private final ServiceRequestRepository requestRepository;
    private final CitizenProfileRepository profileRepository;
    private final ServiceIntegrationRepository integrationRepository;
    private final RequestStatusHistoryRepository historyRepository;
    private final ServiceCatalogClient catalogClient;
    private final IntegrationEventPublisher eventPublisher;
    private final ForwardRequestService forwardRequestService;

    @Override
    @Transactional
    public ServiceRequest submit(SubmitServiceRequestUseCase.Command command) {
        log.info("Submitting service request: keycloakUserId={}, serviceId={}",
                command.keycloakUserId(), command.serviceId());

        // 1. Resolve citizen profile
        CitizenProfile profile = profileRepository
                .findByKeycloakUserId(command.keycloakUserId())
                .orElseThrow(() -> new CitizenProfileNotFoundException(
                        "Please complete your profile before submitting a request."
                ));

        // 2. Validate service exists and is active in service-catalog
        if (!catalogClient.isServiceActive(command.serviceId())) {
            throw new ServiceNotActiveException(
                    "Service " + command.serviceId() + " is not currently available."
            );
        }

        // 3. Resolve integration config for this service
        ServiceIntegration integration = integrationRepository
                .findById(command.serviceId())
                .orElseThrow(() -> new ServiceIntegrationNotFoundException(
                        "No integration configured for serviceId: " + command.serviceId()
                ));

        if (!integration.isEnabled()) {
            throw new IntegrationDisabledException(
                    "Service integration for " + integration.getId() + " is currently disabled."
            );
        }

        // 4. Create and persist the service request
        ServiceRequest request = ServiceRequest.create(
                profile.getId(),
                command.serviceId(),
                integration.getId(),
                command.submissionPayload()
        );
        ServiceRequest saved = requestRepository.save(request);

        // 5. Record initial applicationStatus history
        historyRepository.save(RequestStatusHistory.record(
                saved.getId(),
                null,
                RequestStatus.SUBMITTED,
                command.keycloakUserId(),
                "Request submitted by citizen"
        ));

        // 6. Publish submitted event
        eventPublisher.publishRequestSubmitted(new ServiceRequestSubmittedEvent(
                saved.getId(),
                profile.getId(),
                saved.getServiceId(),
                saved.getReferenceNumber(),
                saved.getSubmittedAt()
        ));

        log.info("Service request created: id={}, ref={}",
                saved.getId(), saved.getReferenceNumber());

        // 7. Trigger async forwarding to agency adapter
        forwardRequestService.forward(saved, integration);

        return requestRepository.findById(saved.getId())
                .orElse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ServiceRequest getById(UUID requestId, String keycloakUserId) {
        ServiceRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ServiceRequestNotFoundException(
                        "Request not found: " + requestId
                ));

        // ownership enforcement — citizen can only see own requests
        CitizenProfile profile = profileRepository
                .findByKeycloakUserId(keycloakUserId)
                .orElseThrow(() -> new CitizenProfileNotFoundException(
                        "No profile found for user: " + keycloakUserId
                ));

        if (!request.getCitizenProfileId().equals(profile.getId())) {
            throw new SecurityException("Access denied to request: " + requestId);
        }

        return request;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceRequest> listForCitizen(String keycloakUserId) {
        CitizenProfile profile = profileRepository
                .findByKeycloakUserId(keycloakUserId)
                .orElseThrow(() -> new CitizenProfileNotFoundException(
                        "No profile found for user: " + keycloakUserId
                ));

        return requestRepository.findByCitizenProfileId(profile.getId());
    }

    @Override
    @Transactional
    public ServiceRequest cancel(CancelServiceRequestUseCase.Command command) {
        log.info("Cancelling request id={} by user={}", command.requestId(), command.keycloakUserId());

        ServiceRequest request = requestRepository.findById(command.requestId())
                .orElseThrow(() -> new ServiceRequestNotFoundException(
                        "Request not found: " + command.requestId()
                ));

        // guard: only cancellable before forwarded to agency
        if (request.getStatus() == RequestStatus.FORWARDED
                || request.getStatus() == RequestStatus.UNDER_REVIEW
                || request.getStatus() == RequestStatus.APPROVED
                || request.getStatus() == RequestStatus.COMPLETED) {
            throw new IllegalStateException(
                    "Request " + command.requestId() + " cannot be cancelled at applicationStatus: "
                            + request.getStatus()
            );
        }

        RequestStatus previous = request.getStatus();
        ServiceRequest cancelled = request.transitionTo(RequestStatus.CANCELLED);
        ServiceRequest saved = requestRepository.save(cancelled);

        historyRepository.save(RequestStatusHistory.record(
                saved.getId(),
                previous,
                RequestStatus.CANCELLED,
                command.keycloakUserId(),
                command.reason()
        ));

        return saved;
    }
}
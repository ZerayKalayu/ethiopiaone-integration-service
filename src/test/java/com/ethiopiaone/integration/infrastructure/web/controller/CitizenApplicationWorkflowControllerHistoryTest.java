package com.ethiopiaone.integration.infrastructure.web.controller;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.application.port.out.CitizenApplicationStatusHistoryRepository;
import com.ethiopiaone.integration.application.service.CitizenApplicationService;
import com.ethiopiaone.integration.application.service.CitizenApplicationAccessGuard;
import com.ethiopiaone.integration.application.service.workflow.CitizenWorkflowOrchestrationService;
import com.ethiopiaone.integration.application.service.workflow.WorkflowTransitionService;
import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowOutcome;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.CitizenApplicationStatusHistory;
import com.ethiopiaone.integration.infrastructure.persistence.adapter.CitizenApplicationStatusHistoryRepositoryAdapter;
import com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper.CitizenApplicationStatusHistoryPersistenceMapper;
import com.ethiopiaone.integration.infrastructure.persistence.entity.CitizenApplicationStatusHistoryEntity;
import com.ethiopiaone.integration.infrastructure.persistence.repository.CitizenApplicationStatusHistoryJpaRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Regression cover for the status-history read path.
 *
 * <p>Two defects combined to make
 * {@code GET /api/v1/citizen-applications/{applicationNumber}/workflow}
 * return an empty {@code history} for every application:
 *
 * <ol>
 *   <li>{@code findByApplicationNumber} was a stub returning {@code List.of()}
 *       (it has to resolve the reference through the owning application repo
 *       first, because the history table keys on the application row id), so
 *       real rows were never reached; and</li>
 *   <li>each history entry was serialised with {@code Map.of}, which rejects
 *       null values — the first entry has no {@code fromStatus} and legacy rows
 *       can carry a null step/outcome/changedBy, so simply implementing the
 *       stub would have turned the silent empty history into a 500.</li>
 * </ol>
 *
 * <p>The adapter test proves the reference resolves to rows; the controller
 * test proves a first entry with a null {@code fromStatus} and a legacy row
 * with null step/outcome serialise without throwing.
 */
class CitizenApplicationWorkflowControllerHistoryTest {

    private final UUID applicationId = UUID.randomUUID();
    private final String referenceNumber = "APP-2026-000001";

    // ── Adapter: reference number must resolve through the application repo ──

    @Test
    void adapterResolvesReferenceNumberToHistoryThroughTheApplicationRepository() {
        CitizenApplicationStatusHistoryJpaRepository jpa = mock(CitizenApplicationStatusHistoryJpaRepository.class);
        CitizenApplicationStatusHistoryPersistenceMapper mapper =
                mock(CitizenApplicationStatusHistoryPersistenceMapper.class);
        CitizenApplicationRepository applications = mock(CitizenApplicationRepository.class);

        CitizenApplication application = CitizenApplication.builder().id(applicationId).build();
        when(applications.findByApplicationNumber(referenceNumber)).thenReturn(Optional.of(application));

        CitizenApplicationStatusHistoryEntity entity = new CitizenApplicationStatusHistoryEntity();
        CitizenApplicationStatusHistory domain = CitizenApplicationStatusHistory.builder()
                .applicationStatus(ApplicationStatus.RECEIVED)
                .build();
        when(jpa.findByCitizenApplicationIdOrderByStatusDateTimeAsc(applicationId))
                .thenReturn(List.of(entity));
        when(mapper.toDomain(entity)).thenReturn(domain);

        CitizenApplicationStatusHistoryRepositoryAdapter adapter =
                new CitizenApplicationStatusHistoryRepositoryAdapter(jpa, mapper, applications);

        List<CitizenApplicationStatusHistory> result = adapter.findByApplicationNumber(referenceNumber);

        assertThat(result).containsExactly(domain);
    }

    @Test
    void adapterReturnsEmptyForUnknownOrBlankReference() {
        CitizenApplicationStatusHistoryJpaRepository jpa = mock(CitizenApplicationStatusHistoryJpaRepository.class);
        CitizenApplicationStatusHistoryPersistenceMapper mapper =
                mock(CitizenApplicationStatusHistoryPersistenceMapper.class);
        CitizenApplicationRepository applications = mock(CitizenApplicationRepository.class);

        when(applications.findByApplicationNumber("nope")).thenReturn(Optional.empty());

        CitizenApplicationStatusHistoryRepositoryAdapter adapter =
                new CitizenApplicationStatusHistoryRepositoryAdapter(jpa, mapper, applications);

        assertThat(adapter.findByApplicationNumber("nope")).isEmpty();
        assertThat(adapter.findByApplicationNumber("  ")).isEmpty();
        assertThat(adapter.findByApplicationNumber(null)).isEmpty();
    }

    // ── Controller: null-tolerant history serialisation ──────────────────────

    @Test
    void controllerSerialisesFirstEntryWithNullFromStatusAndLegacyNullStepWithoutThrowing() {
        CitizenApplicationRepository applications = mock(CitizenApplicationRepository.class);
        CitizenApplicationStatusHistoryRepository historyRepo =
                mock(CitizenApplicationStatusHistoryRepository.class);
        WorkflowTransitionService transitionService = new WorkflowTransitionService();

        CitizenApplication application = CitizenApplication.builder()
                .id(applicationId)
                .applicationNumber(referenceNumber)
                .serviceName("Passport Application")
                .applicationStatus(ApplicationStatus.UNDER_REVIEW)
                .currentWorkflowStep(WorkflowStep.DOCUMENT_VERIFICATION)
                .currentWorkflowOutcome(WorkflowOutcome.STARTED)
                .build();
        when(applications.findByApplicationNumber(referenceNumber)).thenReturn(Optional.of(application));

        // First entry: no fromStatus. Second: legacy row with null step/outcome/changedBy.
        List<CitizenApplicationStatusHistory> history = List.of(
                CitizenApplicationStatusHistory.builder()
                        .applicationStatus(ApplicationStatus.RECEIVED)
                        .workflowStep(WorkflowStep.SUBMISSION)
                        .workflowOutcome(WorkflowOutcome.STARTED)
                        .changedBy("citizen")
                        .build(),
                CitizenApplicationStatusHistory.builder()
                        .applicationStatus(ApplicationStatus.UNDER_REVIEW)
                        .workflowStep(null)
                        .workflowOutcome(null)
                        .changedBy(null)
                        .build());
        when(historyRepo.findByApplicationNumber(referenceNumber)).thenReturn(history);

        CitizenApplicationWorkflowController controller = new CitizenApplicationWorkflowController(
                mock(CitizenWorkflowOrchestrationService.class),
                applications,
                historyRepo,
                mock(CitizenApplicationService.class),
                transitionService,
                mock(CitizenApplicationAccessGuard.class));
        Map<String, Object> body = controller.getWorkflowState(referenceNumber).getBody();

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> serialised = (List<Map<String, Object>>) body.get("history");

        assertThat(serialised).hasSize(2);
        assertThat(serialised.get(0)).containsEntry("fromStatus", null).containsEntry("toStatus", "RECEIVED");
        assertThat(serialised.get(1))
                .containsEntry("fromStatus", "RECEIVED")
                .containsEntry("toStatus", "UNDER_REVIEW")
                .containsEntry("step", null)
                .containsEntry("outcome", null)
                .containsEntry("changedBy", "system");
    }

    @Test
    void controllerReturnsEmptyHistoryWhenRepositoryHasNone() {
        CitizenApplicationRepository applications = mock(CitizenApplicationRepository.class);
        CitizenApplicationStatusHistoryRepository historyRepo =
                mock(CitizenApplicationStatusHistoryRepository.class);

        CitizenApplication application = CitizenApplication.builder()
                .id(applicationId)
                .applicationNumber(referenceNumber)
                .serviceName("Passport Application")
                .applicationStatus(ApplicationStatus.APPROVED)
                .currentWorkflowStep(WorkflowStep.ISSUANCE)
                .currentWorkflowOutcome(WorkflowOutcome.APPROVED)
                .build();
        when(applications.findByApplicationNumber(referenceNumber)).thenReturn(Optional.of(application));
        when(historyRepo.findByApplicationNumber(referenceNumber)).thenReturn(List.of());

        CitizenApplicationWorkflowController controller = new CitizenApplicationWorkflowController(
                mock(CitizenWorkflowOrchestrationService.class),
                applications,
                historyRepo,
                mock(CitizenApplicationService.class),
                new WorkflowTransitionService(),
                mock(CitizenApplicationAccessGuard.class));

        Map<String, Object> body = controller.getWorkflowState(referenceNumber).getBody();

        assertThat(body.get("history")).isEqualTo(List.of());
    }
}
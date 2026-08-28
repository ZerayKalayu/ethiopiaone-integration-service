package com.ethiopiaone.integration.infrastructure.workflow.camunda;

import com.ethiopiaone.integration.application.port.out.WorkflowInstanceRepository;
import com.ethiopiaone.integration.application.service.workflow.CitizenWorkflowOrchestrationService;
import com.ethiopiaone.integration.application.service.workflow.WorkflowProperties;
import com.ethiopiaone.integration.domain.enums.WorkflowInstanceStatus;
import com.ethiopiaone.integration.domain.model.WorkflowInstance;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically reconciles the local workflow_task mirror against the engine
 * for every ACTIVE instance so tasks acted on outside this service (e.g. via
 * Camunda's Tasklist or Postman) are reflected in PostgreSQL.
 *
 * COMPLETED instances are also reconciled so that instances that were
 * prematurely marked COMPLETED while the engine still reports open user tasks
 * (a completion/indexing race) can be re-activated and their remaining tasks
 * mirrored. {@link CitizenWorkflowOrchestrationService#reconcileInstance}
 * handles the re-activation when engine tasks are still present.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkflowTaskReconciliationScheduler {

    private final WorkflowInstanceRepository instanceRepository;
    private final CitizenWorkflowOrchestrationService orchestrationService;
    private final WorkflowProperties workflowProperties;

    @Scheduled(fixedDelayString = "${ethiopiaone.workflow.task-sync-interval-ms:30000}")
    public void reconcileActiveInstances() {
        if (!workflowProperties.isTaskSyncEnabled()) {
            return;
        }

        var instances = instanceRepository.findAll().stream()
                .filter(i -> i.getStatus() == WorkflowInstanceStatus.ACTIVE
                        || i.getStatus() == WorkflowInstanceStatus.COMPLETED)
                .toList();

        if (instances.isEmpty()) {
            return;
        }

        log.debug("Reconciling {} active instances", instances.size());

        for (WorkflowInstance instance : instances) {
            try {
                orchestrationService.reconcileInstance(instance);
            } catch (RuntimeException ex) {
                log.warn("Reconciliation failed for processInstanceKey={}: {}",
                        instance.getProcessInstanceKey(), ex.getMessage());
            }
        }
    }
}

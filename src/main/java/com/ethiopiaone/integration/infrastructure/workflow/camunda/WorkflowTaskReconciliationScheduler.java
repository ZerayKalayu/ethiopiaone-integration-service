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
 * for every ACTIVE instance (plus COMPLETED instances, so instances that were
 * prematurely marked COMPLETED can self-heal), so tasks acted on outside this
 * service (e.g. via Camunda's Tasklist or Postman) are reflected in
 * PostgreSQL. The Zeebe 8.6 client has no user-task event stream, so polling
 * the query API is the self-healing mechanism here.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkflowTaskReconciliationScheduler {

    private final WorkflowInstanceRepository instanceRepository;
    private final CitizenWorkflowOrchestrationService orchestrationService;
    private final WorkflowProperties workflowProperties;

    @Scheduled(fixedDelayString = "${ethiopiaone.workflow.task-sync-interval-ms:15000}")
    public void reconcileActiveInstances() {
        if (!workflowProperties.isTaskSyncEnabled()) {
            return;
        }

        instanceRepository.findAll().stream()
                .filter(i -> i.getStatus() == WorkflowInstanceStatus.ACTIVE
                        || i.getStatus() == WorkflowInstanceStatus.COMPLETED)
                .forEach(instance -> {
                    try {
                        orchestrationService.reconcileInstance(instance);
                    } catch (RuntimeException ex) {
                        log.warn("Reconciliation failed for processInstanceKey={}: {}",
                                instance.getProcessInstanceKey(), ex.getMessage());
                    }
                });
    }
}

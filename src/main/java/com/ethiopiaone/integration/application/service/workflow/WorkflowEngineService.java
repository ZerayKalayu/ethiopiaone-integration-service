package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.WorkflowDefinitionRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowEngine;
import com.ethiopiaone.integration.domain.exception.WorkflowDefinitionNotFoundException;
import com.ethiopiaone.integration.domain.model.DeployedWorkflowDefinition;
import com.ethiopiaone.integration.domain.model.WorkflowDefinition;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowEngineService {

    private final WorkflowEngine workflowEngine;
    private final WorkflowDefinitionRepository definitionRepository;
    private final ProcessDefinitionMetadataService processDefinitionMetadataService;
    private final ServiceAutoBindingService autoBindingService;

    @Transactional
    public WorkflowDefinition deploy(byte[] resourceBytes, String resourceName) {
        DeployedWorkflowDefinition deployed = workflowEngine.deploy(resourceBytes, resourceName);

        // DMN resources carry no BPMN process (no user tasks, no engine process
        // mirror), so they register nothing in the definition/metadata tables.
        // Return a transient acknowledgement, keeping the deploy flow uniform.
        if (isDecisionResource(resourceName)) {
            log.info("Auto-deployed decision '{}' (version={}, decisionKey={})",
                    deployed.bpmnProcessId(), deployed.version(), deployed.processDefinitionKey());
            return WorkflowDefinition.builder()
                    .bpmnProcessId(deployed.bpmnProcessId())
                    .processDefinitionKey(deployed.processDefinitionKey())
                    .version(deployed.version())
                    .resourceName(deployed.resourceName())
                    .build();
        }

        // Idempotent re-deploy: the broker assigns the same processDefinitionKey when the
        // BPMN is unchanged (e.g. after the broker restarted and the local mirror was kept).
        // Reuse the existing mirror row instead of inserting a duplicate key.
        WorkflowDefinition definition = definitionRepository.findByProcessDefinitionKey(deployed.processDefinitionKey())
                .orElseGet(() -> persist(deployed));

        // Register per-user-task metadata discovered from the model. Additive; a process
        // without discoverable metadata (e.g. passport) simply records nothing.
        processDefinitionMetadataService.register(
                resourceBytes,
                deployed.bpmnProcessId(),
                deployed.processDefinitionKey(),
                deployed.version(),
                deployed.resourceName(),
                null
        );

        // Make the process invokable through the citizen-application path by
        // creating a service_workflow_binding, matching the capture flow.
        autoBindingService.autoBind(deployed.bpmnProcessId(), deployed.processDefinitionKey());

        return definition;
    }

    private boolean isDecisionResource(String resourceName) {
        return resourceName != null && resourceName.toLowerCase().endsWith(".dmn");
    }

    private WorkflowDefinition persist(DeployedWorkflowDefinition deployed) {
        WorkflowDefinition definition = WorkflowDefinition.builder()
                .bpmnProcessId(deployed.bpmnProcessId())
                .processDefinitionKey(deployed.processDefinitionKey())
                .version(deployed.version())
                .resourceName(deployed.resourceName())
                .build();

        WorkflowDefinition saved = definitionRepository.save(definition);
        log.info("Workflow definition persisted: bpmnProcessId={} version={}",
                saved.getBpmnProcessId(), saved.getVersion());
        return saved;
    }

    public List<WorkflowDefinition> getAllDefinitions() {
        return definitionRepository.findAll();
    }

    public WorkflowDefinition getLatestDefinition(String bpmnProcessId) {
        return definitionRepository.findLatestByBpmnProcessId(bpmnProcessId)
                .orElseThrow(() -> new WorkflowDefinitionNotFoundException(bpmnProcessId));
    }
}

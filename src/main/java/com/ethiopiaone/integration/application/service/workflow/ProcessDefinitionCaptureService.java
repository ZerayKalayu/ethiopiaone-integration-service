package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.ServiceWorkflowBindingRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowDefinitionRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowEngine;
import com.ethiopiaone.integration.domain.model.EngineProcessDefinition;
import com.ethiopiaone.integration.domain.model.WorkflowDefinition;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Discovers process definitions that were deployed to the Camunda engine
 * externally (e.g. by a client via Camunda Operate / Modeler) and captures
 * them into the local mirror ({@code workflow_definition} + metadata) so they
 * become visible/triggerable through the standard citizen-application path.
 *
 * <p>Unlike the deploy path (which pushes BPMN we author), this is a read /
 * reconcile flow: it never re-deploys anything, it just records what is
 * already there. Newly captured processes can optionally be auto-bound to a
 * service so citizens can start instances right away.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessDefinitionCaptureService {

    private final WorkflowEngine workflowEngine;
    private final WorkflowDefinitionRepository definitionRepository;
    private final ProcessDefinitionMetadataService metadataService;
    private final ServiceAutoBindingService autoBindingService;
    private final DefinitionSyncProperties syncProperties;

    /**
     * Runs one capture pass. Returns the number of newly captured definitions.
     */
    @Transactional
    public int sync() {
        List<EngineProcessDefinition> engineDefs = workflowEngine.listDeployedProcessDefinitions();
        if (engineDefs.isEmpty()) {
            log.info("Definition capture: no process definitions found on the engine");
            return 0;
        }

        int captured = 0;
        for (EngineProcessDefinition engineDef : engineDefs) {
            if (definitionRepository.findByProcessDefinitionKey(engineDef.processDefinitionKey()).isPresent()) {
                continue;
            }
            // Keep the mirror at "latest version per process" semantics: ignore
            // historical lower versions of a process we already know.
            Optional<WorkflowDefinition> localLatest =
                    definitionRepository.findLatestByBpmnProcessId(engineDef.bpmnProcessId());
            if (localLatest.isPresent()
                    && engineDef.version() <= localLatest.get().getVersion()) {
                continue;
            }
            if (capture(engineDef)) {
                captured++;
            }
        }
        log.info("Definition capture: found {} engine definitions, captured {} new",
                engineDefs.size(), captured);
        return captured;
    }

    /**
     * Captures and optionally auto-binds a single process definition that is
     * not yet present in the local mirror.
     */
    private boolean capture(EngineProcessDefinition engineDef) {
        byte[] xml = workflowEngine.getProcessDefinitionXml(engineDef.processDefinitionKey());
        if (xml.length == 0) {
            log.warn("Definition capture: empty XML for {} (key={}), skipping",
                    engineDef.bpmnProcessId(), engineDef.processDefinitionKey());
            return false;
        }

        String resourceName = engineDef.resourceName() != null
                ? engineDef.resourceName()
                : (engineDef.bpmnProcessId() + ".bpmn");

        WorkflowDefinition definition = WorkflowDefinition.builder()
                .bpmnProcessId(engineDef.bpmnProcessId())
                .processDefinitionKey(engineDef.processDefinitionKey())
                .version(engineDef.version())
                .resourceName(resourceName)
                .deployedAt(LocalDateTime.now())
                .build();
        definitionRepository.save(definition);

        metadataService.register(
                xml,
                engineDef.bpmnProcessId(),
                engineDef.processDefinitionKey(),
                engineDef.version(),
                resourceName,
                null
        );

        if (syncProperties.isAutoBind()) {
            autoBindingService.autoBind(engineDef);
        }

        log.info("Captured externally-deployed process '{}' (key={}, version={})",
                engineDef.bpmnProcessId(), engineDef.processDefinitionKey(), engineDef.version());
        return true;
    }

    /**
     * Returns the list of engine definitions that are not yet locally captured
     * (a dry-run view, useful for a preview endpoint).
     */
    public List<EngineProcessDefinition> pending() {
        List<EngineProcessDefinition> result = new ArrayList<>();
        for (EngineProcessDefinition engineDef : workflowEngine.listDeployedProcessDefinitions()) {
            if (definitionRepository.findByProcessDefinitionKey(engineDef.processDefinitionKey()).isPresent()) {
                continue;
            }
            Optional<WorkflowDefinition> localLatest =
                    definitionRepository.findLatestByBpmnProcessId(engineDef.bpmnProcessId());
            if (localLatest.isPresent()
                    && engineDef.version() <= localLatest.get().getVersion()) {
                continue;
            }
            result.add(engineDef);
        }
        return result;
    }
}

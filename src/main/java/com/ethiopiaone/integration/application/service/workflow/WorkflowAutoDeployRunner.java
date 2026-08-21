package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.domain.model.WorkflowDefinition;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

/**
 * Deploys the configured BPMN resource(s) to the workflow engine at startup.
 * Controlled by {@code ethiopiaone.workflow.auto-deploy-enabled}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkflowAutoDeployRunner implements ApplicationRunner {

    private static final int MAX_ATTEMPTS = 5;
    private static final long RETRY_DELAY_MS = 10_000;

    private final WorkflowEngineService workflowEngineService;
    private final WorkflowProperties workflowProperties;
    private final ResourceLoader resourceLoader;

    @Override
    public void run(ApplicationArguments args) {
        if (!workflowProperties.isAutoDeployEnabled()) {
            log.info("Workflow auto-deploy disabled (ethiopiaone.workflow.auto-deploy-enabled=false)");
            return;
        }

        Resource resource = resourceLoader.getResource(workflowProperties.getAutoDeployResource());
        if (!resource.exists()) {
            throw new IllegalStateException(
                    "Auto-deploy resource not found: " + workflowProperties.getAutoDeployResource());
        }

        Exception lastFailure = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try (var in = resource.getInputStream()) {
                String resourceName = resource.getFilename() != null
                        ? resource.getFilename()
                        : workflowProperties.getAutoDeployResource();
                WorkflowDefinition definition =
                        workflowEngineService.deploy(in.readAllBytes(), resourceName);
                log.info("Auto-deployed process '{}' version {} (processDefinitionKey={})",
                        definition.getBpmnProcessId(),
                        definition.getVersion(),
                        definition.getProcessDefinitionKey());
                return;
            } catch (Exception ex) {
                lastFailure = ex;
                if (attempt < MAX_ATTEMPTS) {
                    log.warn("Workflow auto-deploy attempt {}/{} failed: {}. Retrying in {}ms",
                            attempt, MAX_ATTEMPTS, ex.getMessage(), RETRY_DELAY_MS);
                    try {
                        Thread.sleep(RETRY_DELAY_MS);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException("Interrupted during auto-deploy retry", ie);
                    }
                }
            }
        }
        throw new IllegalStateException("Workflow auto-deploy failed for " + resource, lastFailure);
    }
}

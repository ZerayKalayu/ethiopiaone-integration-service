package com.ethiopiaone.integration.infrastructure.workflow.camunda;

import com.ethiopiaone.integration.application.service.workflow.DefinitionSyncProperties;
import com.ethiopiaone.integration.application.service.workflow.ProcessDefinitionCaptureService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically captures process definitions that were deployed to the Camunda
 * engine externally (e.g. by a client via Camunda Operate / Modeler), keeping
 * the local mirror in sync without any manual action. Gated by
 * {@code ethiopiaone.workflow.definition-sync.enabled}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DefinitionCaptureScheduler {

    private final DefinitionSyncProperties syncProperties;
    private final ProcessDefinitionCaptureService captureService;

    @Scheduled(fixedDelayString = "${ethiopiaone.workflow.definition-sync.interval-ms:60000}")
    public void captureExternallyDeployedDefinitions() {
        if (!syncProperties.isEnabled()) {
            return;
        }
        try {
            int captured = captureService.sync();
            if (captured > 0) {
                log.info("Definition capture scheduler captured {} new process definition(s)",
                        captured);
            }
        } catch (RuntimeException ex) {
            log.warn("Definition capture scheduler iteration failed: {}", ex.getMessage());
        }
    }
}

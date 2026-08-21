package com.ethiopiaone.integration.application.service.workflow;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Seeds the service_workflow_binding table from the configured process
 * definitions on startup. Idempotent upsert, safe to run on every boot.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkflowBindingSeeder implements ApplicationRunner {

    private final WorkflowBindingService bindingService;

    @Override
    public void run(ApplicationArguments args) {
        int before = bindingService.listAll().size();
        bindingService.seedFromConfig();
        int after = bindingService.listAll().size();
        if (after > 0) {
            log.info("Service-workflow bindings seeded: {} (was {})", after, before);
        }
    }
}

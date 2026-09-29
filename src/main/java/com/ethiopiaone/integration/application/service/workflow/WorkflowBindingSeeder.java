package com.ethiopiaone.integration.application.service.workflow;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * On startup, checks that every configured process definition has a
 * {@code service_workflow_binding} row and warns about the ones that do not.
 * Read-only: it never inserts or updates bindings, and it never fails startup.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkflowBindingSeeder implements ApplicationRunner {

    private final WorkflowBindingService bindingService;

    @Override
    public void run(ApplicationArguments args) {
        bindingService.seedFromConfig();
        log.info("Service-workflow bindings: {} row(s) in place; configuration checked (read-only)",
                bindingService.listAll().size());
    }
}

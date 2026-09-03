package com.ethiopiaone.integration.application.service.workflow;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Controls automatic capture of process definitions that are deployed to the
 * Camunda engine externally (e.g. by a client via Camunda Operate / Modeler).
 * Uses the Camunda 8 REST API to enumerate definitions and fetch their BPMN
 * XML, so they appear in our local mirror and can be auto-bound to a service.
 *
 * <p>Defaults mirror the {@code camunda.client} self-managed settings (basic
 * auth, demo/demo) used by the rest of the workflow integration.</p>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "ethiopiaone.workflow.definition-sync")
public class DefinitionSyncProperties {

    /** Master switch for the periodic capture job. */
    private boolean enabled = false;

    /** Polling interval in milliseconds. */
    private long intervalMs = 60_000;

    /** Auto-create a service_workflow_binding for newly captured processes. */
    private boolean autoBind = true;

    /** Camunda 8 REST API base URL (the Zeebe Gateway REST endpoint). */
    private String baseUrl = "http://camunda:8080";

    /** Camunda REST API username (self-managed basic auth). */
    private String username = "demo";

    /** Camunda REST API password (self-managed basic auth). */
    private String password = "demo";
}

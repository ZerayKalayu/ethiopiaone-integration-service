package com.ethiopiaone.integration.domain.model;

import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A deployed BPMN definition (process) recorded in the legacy mirror.
 * Mirror of the engine's process definition metadata.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowDefinition {

    private UUID id;
    private String bpmnProcessId;
    private Long processDefinitionKey;
    private Integer version;
    private String resourceName;
    private LocalDateTime deployedAt;
}

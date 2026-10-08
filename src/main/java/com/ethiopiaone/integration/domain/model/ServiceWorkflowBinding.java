package com.ethiopiaone.integration.domain.model;

import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Binds a citizen service (citizen_applications.service_id) to the Camunda
 * BPMN process that handles its workflow. One service -> one process.
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class ServiceWorkflowBinding {

    private UUID id;
    private UUID serviceId;
    private String serviceName;
    private String serviceCategory;
    private String bpmnProcessId;
    private Long processDefinitionKey;
    private boolean active;
    private String lifecycleStatus;
    private Long packageId;
    private String serviceType;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

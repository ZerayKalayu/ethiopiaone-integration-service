package com.ethiopiaone.integration.domain.model;

import com.ethiopiaone.integration.domain.enums.WorkflowInstanceStatus;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * A legacy workflow instance (Camunda-mirror record), correlated to a
 * citizen application via the businessKey (applicationNumber).
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowInstance {

    private UUID id;
    private Long processInstanceKey;
    private String bpmnProcessId;
    private Long processDefinitionKey;
    private String businessKey;
    private UUID correlationId;
    private UUID citizenApplicationId;
    private WorkflowInstanceStatus status;
    private Map<String, Object> variables;
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
}

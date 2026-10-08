package com.ethiopiaone.integration.customwf.application.service.dto;

/**
 * Tasklist-style row for an open (CREATED/ASSIGNED) custom-engine user task,
 * enriched with instance context (process name, business key) and the
 * Camunda-scale priority used for display ordering and urgency chips.
 */
public record TasklistTaskRow(
        Long id,
        String instanceKey,
        String definitionKey,
        String processName,
        String businessKey,
        String elementId,
        String taskName,
        String assignee,
        String state,
        String candidateGroups,
        String formId,
        String formKey,
        int priority,
        String createdAt
) {
}

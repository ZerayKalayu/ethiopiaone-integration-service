package com.ethiopiaone.integration.customwf.application.service.dto;

/**
 * Tasklist-style row for one published (latest) custom-engine process:
 * the fields Camunda's Tasklist "Processes" tab shows on its process cards.
 */
public record TasklistProcessRow(
        Long id,
        String definitionKey,
        String bpmnProcessId,
        String name,
        Integer version,
        boolean active,
        boolean hasStartForm
) {
}

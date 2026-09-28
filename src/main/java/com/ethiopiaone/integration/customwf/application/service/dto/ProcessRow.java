package com.ethiopiaone.integration.customwf.application.service.dto;

/**
 * Operate-style row for the Processes list: one deployed definition version
 * with its instance/incident counters.
 */
public record ProcessRow(
        Long id,
        String definitionKey,
        String processId,
        String processName,
        String name,
        Integer version,
        boolean active,
        String deployedAt,
        long runningInstances,
        long completedInstances,
        long totalInstances,
        long incidents
) {
}

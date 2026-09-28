package com.ethiopiaone.integration.customwf.application.service.dto;

/**
 * Global Process Dashboard counters across all custom-engine instances.
 * {@code runningCount} covers every non-terminal status (ACTIVE + SUSPENDED +
 * INCIDENT); the specific statuses are broken out for the Operate-style
 * "Active Process Instances" and "Process Instances with Incident" tiles.
 */
public record CustomWfProcessSummary(
        long runningCount,
        long activeCount,
        long incidentCount,
        long suspendedCount
) {
}
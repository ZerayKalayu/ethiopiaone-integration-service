package com.ethiopiaone.integration.customwf.application.service.dto;

/**
 * Operate-style Process Instance row for the Process Instances table: a
 * custom-engine instance enriched with its resolved process name.
 */
public record InstanceRow(
        String instanceKey,
        String processName,
        String definitionKey,
        Integer definitionVersion,
        String status,
        String businessKey,
        String startedAt,
        String endedAt
) {
}
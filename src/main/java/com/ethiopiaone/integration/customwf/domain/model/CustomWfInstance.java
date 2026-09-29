package com.ethiopiaone.integration.customwf.domain.model;

import com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * A running/completed process instance of the custom engine. Variables are
 * stored as an immutable snapshot; the engine updates them by saving a new
 * instance row via the repository. {@code incidentElementId}/{@code incidentMessage}
 * populate while the instance is in {@code INCIDENT} state (Operate-style).
 * {@code packageId} is the workflow package this instance ran under; it stays
 * {@code null} until the start-time package resolution step pins it.
 */
public record CustomWfInstance(
        Long id,
        String instanceKey,
        Long definitionId,
        String definitionKey,
        Integer definitionVersion,
        String businessKey,
        CustomWfInstanceStatus status,
        Map<String, Object> variables,
        LocalDateTime startedAt,
        LocalDateTime endedAt,
        String incidentElementId,
        String incidentMessage,
        Long packageId
) {

    public static CustomWfInstance create(
            Long definitionId,
            String definitionKey,
            Integer definitionVersion,
            String businessKey,
            Map<String, Object> variables,
            Long packageId
    ) {
        return new CustomWfInstance(
                null,
                UUID.randomUUID().toString(),
                definitionId,
                definitionKey,
                definitionVersion,
                businessKey,
                CustomWfInstanceStatus.ACTIVE,
                Map.copyOf(variables.entrySet().stream()
                        .filter(e -> e.getValue() != null)
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue))),
                LocalDateTime.now(),
                null,
                null,
                null,
                packageId
        );
    }

    public CustomWfInstance withVariables(Map<String, Object> variables) {
        return new CustomWfInstance(id, instanceKey, definitionId, definitionKey, definitionVersion,
                businessKey, status, Map.copyOf(variables.entrySet().stream()
                        .filter(e -> e.getValue() != null)
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue))),
                startedAt, endedAt, incidentElementId, incidentMessage, packageId);
    }

    public CustomWfInstance withStatus(CustomWfInstanceStatus status) {
        return new CustomWfInstance(id, instanceKey, definitionId, definitionKey, definitionVersion,
                businessKey, status, variables, startedAt, endedAt,
                incidentElementId, incidentMessage, packageId);
    }

    public CustomWfInstance withStatusAndIncident(
            CustomWfInstanceStatus status,
            String incidentElementId,
            String incidentMessage
    ) {
        return new CustomWfInstance(id, instanceKey, definitionId, definitionKey, definitionVersion,
                businessKey, status, variables, startedAt, endedAt,
                incidentElementId, incidentMessage, packageId);
    }
}

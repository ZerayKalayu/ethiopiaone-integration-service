package com.ethiopiaone.integration.domain.model;

/**
 * An incident on the workflow engine. Incidents are created when the engine
 * encounters an error it cannot resolve automatically (e.g. a gateway with
 * no matching condition due to a missing variable).
 */
public record EngineIncident(
        long incidentKey,
        long processInstanceKey,
        String elementId,
        String errorMessage,
        String state
) {
}

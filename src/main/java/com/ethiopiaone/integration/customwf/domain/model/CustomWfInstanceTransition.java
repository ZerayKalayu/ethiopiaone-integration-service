package com.ethiopiaone.integration.customwf.domain.model;

import com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfTransitionType;

import java.time.LocalDateTime;

/**
 * A single recorded process-instance state transition (Operate-style trace).
 * Immutable; written at every instance status change for replay in the UI.
 */
public record CustomWfInstanceTransition(
        Long id,
        String instanceKey,
        CustomWfInstanceStatus fromStatus,
        CustomWfInstanceStatus toStatus,
        CustomWfTransitionType transition,
        String elementId,
        String message,
        LocalDateTime occurredAt
) {

    public static CustomWfInstanceTransition of(
            String instanceKey,
            CustomWfInstanceStatus fromStatus,
            CustomWfInstanceStatus toStatus,
            CustomWfTransitionType transition,
            String elementId,
            String message
    ) {
        return new CustomWfInstanceTransition(null, instanceKey, fromStatus, toStatus,
                transition, elementId, message, LocalDateTime.now());
    }
}

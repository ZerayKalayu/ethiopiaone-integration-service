package com.ethiopiaone.integration.customwf.domain.model;

import com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfTransitionType;

import java.time.LocalDateTime;

/**
 * A process-instance level state transition event (Operate-style), streamed to
 * SSE subscribers on the {@code instance} event name. Complements the per-token
 * {@link CustomWfTokenEvent} which drives the green-token animation.
 */
public record CustomWfInstanceEvent(
        String instanceKey,
        CustomWfInstanceStatus fromStatus,
        CustomWfInstanceStatus toStatus,
        CustomWfTransitionType transition,
        String elementId,
        String message,
        LocalDateTime at
) {

    public static CustomWfInstanceEvent of(
            String instanceKey,
            CustomWfInstanceStatus fromStatus,
            CustomWfInstanceStatus toStatus,
            CustomWfTransitionType transition,
            String elementId,
            String message
    ) {
        return new CustomWfInstanceEvent(instanceKey, fromStatus, toStatus, transition,
                elementId, message, LocalDateTime.now());
    }
}

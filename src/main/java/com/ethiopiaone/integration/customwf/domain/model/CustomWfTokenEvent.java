package com.ethiopiaone.integration.customwf.domain.model;

import java.time.LocalDateTime;

/**
 * Streamed token transition, one per token insert/update. The UI replays
 * entries on connect and follows live ones to animate the green token.
 */
public record CustomWfTokenEvent(
        String instanceKey,
        String elementId,
        String elementType,
        String transition,   // ACTIVATED | COMPLETED | CANCELED
        LocalDateTime at
) {

    public static CustomWfTokenEvent activated(String instanceKey, String elementId, String elementType) {
        return new CustomWfTokenEvent(instanceKey, elementId, elementType, "ACTIVATED", LocalDateTime.now());
    }

    public static CustomWfTokenEvent completed(String instanceKey, String elementId, String elementType) {
        return new CustomWfTokenEvent(instanceKey, elementId, elementType, "COMPLETED", LocalDateTime.now());
    }
}
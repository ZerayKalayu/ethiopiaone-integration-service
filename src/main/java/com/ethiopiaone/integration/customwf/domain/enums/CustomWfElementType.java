package com.ethiopiaone.integration.customwf.domain.enums;

/**
 * Flow-node kinds understood by the custom engine. Boundary events,
 * sub-processes and message events are intentionally out of scope for v1.
 */
public enum CustomWfElementType {
    START_EVENT,
    END_EVENT,
    USER_TASK,
    SERVICE_TASK,
    EXCLUSIVE_GATEWAY,
    PARALLEL_GATEWAY
}
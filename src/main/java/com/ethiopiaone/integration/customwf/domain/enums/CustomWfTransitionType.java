package com.ethiopiaone.integration.customwf.domain.enums;

/**
 * Named state transitions recorded in the instance transition history,
 * mirroring how Camunda Operate exposes process-instance state transitions.
 */
public enum CustomWfTransitionType {
    STARTED,
    ACTIVE,
    SUSPENDED,
    RESUMED,
    INCIDENT,
    INCIDENT_RESOLVED,
    COMPLETED,
    TERMINATED,
    CANCELED
}

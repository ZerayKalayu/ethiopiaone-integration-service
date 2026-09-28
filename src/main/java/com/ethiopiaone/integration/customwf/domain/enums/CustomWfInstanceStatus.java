package com.ethiopiaone.integration.customwf.domain.enums;

/**
 * Lifecycle of a custom-engine process instance (Operate-style).
 * <p>
 * Mirrors Camunda Operate's process-instance lifecycle:
 * <ul>
 *   <li>{@code ACTIVE} - instance has at least one active token and is running.</li>
 *   <li>{@code SUSPENDED} - user explicitly paused the instance; no auto-advance,
 *       tasks complete, or incidents fire until resumed.</li>
 *   <li>{@code INCIDENT} - a service task failed; the instance is blocked and can
 *       be inspected/resolved.</li>
 *   <li>{@code COMPLETED} - every token reached an end state without incident.</li>
 *   <li>{@code TERMINATED} - engine forcibly stopped active tokens.</li>
 *   <li>{@code CANCELED} - user explicitly canceled the instance (Operate cancel).</li>
 * </ul>
 */
public enum CustomWfInstanceStatus {
    ACTIVE,
    SUSPENDED,
    INCIDENT,
    COMPLETED,
    TERMINATED,
    CANCELED
}

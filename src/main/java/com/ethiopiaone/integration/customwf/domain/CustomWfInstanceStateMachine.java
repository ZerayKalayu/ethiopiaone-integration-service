package com.ethiopiaone.integration.customwf.domain;

import com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus;

import java.util.EnumSet;
import java.util.Set;

/**
 * Operate-style process-instance state machine for the custom engine.
 * <p>
 * Encodes the legal transitions between instance statuses so {@code suspend},
 * {@code resume}, {@code cancel}, {@code terminate}, {@code resolve-incident}
 * and natural completion are consistent and predictable. Terminal statuses
 * ({@code COMPLETED}, {@code TERMINATED}, {@code CANCELED}) accept no further
 * transition.
 */
public final class CustomWfInstanceStateMachine {

    private static final Set<CustomWfInstanceStatus> TERMINAL = EnumSet.of(
            CustomWfInstanceStatus.COMPLETED,
            CustomWfInstanceStatus.TERMINATED,
            CustomWfInstanceStatus.CANCELED);

    private CustomWfInstanceStateMachine() {
    }

    public static boolean isTerminal(CustomWfInstanceStatus s) {
        return TERMINAL.contains(s);
    }

    /**
     * True if a transition from {@code from} to {@code to} is legal.
     */
    public static boolean canTransition(CustomWfInstanceStatus from, CustomWfInstanceStatus to) {
        if (from == null) {
            // Instance creation lands directly in ACTIVE.
            return to == CustomWfInstanceStatus.ACTIVE;
        }
        if (isTerminal(from)) {
            return false;
        }
        return switch (from) {
            case ACTIVE -> to == CustomWfInstanceStatus.SUSPENDED
                    || to == CustomWfInstanceStatus.INCIDENT
                    || to == CustomWfInstanceStatus.COMPLETED
                    || to == CustomWfInstanceStatus.TERMINATED
                    || to == CustomWfInstanceStatus.CANCELED;
            case SUSPENDED -> to == CustomWfInstanceStatus.ACTIVE
                    || to == CustomWfInstanceStatus.TERMINATED
                    || to == CustomWfInstanceStatus.CANCELED;
            case INCIDENT -> to == CustomWfInstanceStatus.ACTIVE
                    || to == CustomWfInstanceStatus.TERMINATED
                    || to == CustomWfInstanceStatus.CANCELED
                    || to == CustomWfInstanceStatus.SUSPENDED;
            default -> false;
        };
    }
}

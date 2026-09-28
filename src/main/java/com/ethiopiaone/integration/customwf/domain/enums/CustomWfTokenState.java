package com.ethiopiaone.integration.customwf.domain.enums;

/**
 * Individual token lifecycle. A token is spawned at the start event, moves
 * element-to-element, and is written COMPLETED once it leaves an element.
 */
public enum CustomWfTokenState {
    ACTIVE,
    COMPLETED,
    CANCELED
}
package com.ethiopiaone.integration.customwf.infrastructure.web.dto;

/**
 * Assigns a task to a user. assignee may be null → "system".
 */
public record CustomWfTaskClaimRequest(String assignee) {
}
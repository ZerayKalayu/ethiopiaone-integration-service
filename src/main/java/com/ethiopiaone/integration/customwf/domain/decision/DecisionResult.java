package com.ethiopiaone.integration.customwf.domain.decision;

/**
 * Outcome of a built-in decision evaluation. {@code decision} carries the
 * gateway-facing value ({@code "approved"}/{@code "rejected"} for business
 * eligibility); {@code reason} is a human-readable explanation surfaced in
 * process variables for dashboards and debugging.
 */
public record DecisionResult(String decisionId, String decision, String reason) {

    public DecisionResult {
        if (decisionId == null || decisionId.isBlank()) {
            throw new IllegalArgumentException("decisionId is required");
        }
        if (decision == null || decision.isBlank()) {
            throw new IllegalArgumentException("decision is required");
        }
    }
}

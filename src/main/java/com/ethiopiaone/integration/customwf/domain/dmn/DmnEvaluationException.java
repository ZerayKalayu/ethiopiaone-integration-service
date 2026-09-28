package com.ethiopiaone.integration.customwf.domain.dmn;

/**
 * Raised for any DMN problem: a malformed decision table, a unary test that will
 * not parse, a hit-policy violation (UNIQUE matched twice, ANY with conflicting
 * outputs) or an unresolvable {@code requiredDecision}. Surfaced by the
 * {@code decision-eval} handler, which turns it into a process incident.
 */
public class DmnEvaluationException extends RuntimeException {

    public DmnEvaluationException(String message) {
        super(message);
    }

    public DmnEvaluationException(String message, Throwable cause) {
        super(message, cause);
    }
}

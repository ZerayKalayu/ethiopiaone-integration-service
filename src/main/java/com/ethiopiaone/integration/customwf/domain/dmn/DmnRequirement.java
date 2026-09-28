package com.ethiopiaone.integration.customwf.domain.dmn;

/**
 * An {@code informationRequirement} of a decision: either a DRG-level
 * {@code requiredInput} or another {@code requiredDecision} in the same graph.
 * The referenced id is kept without its leading {@code #}.
 */
public record DmnRequirement(Kind kind, String ref) {

    public enum Kind {
        INPUT,
        DECISION
    }

    public DmnRequirement {
        if (ref == null || ref.isBlank()) {
            throw new IllegalArgumentException("information requirement has no href");
        }
        ref = ref.trim();
        if (ref.startsWith("#")) {
            ref = ref.substring(1);
        }
        if (kind == null) {
            throw new IllegalArgumentException("information requirement has no kind");
        }
    }

    public static DmnRequirement input(String href) {
        return new DmnRequirement(Kind.INPUT, href);
    }

    public static DmnRequirement decision(String href) {
        return new DmnRequirement(Kind.DECISION, href);
    }
}

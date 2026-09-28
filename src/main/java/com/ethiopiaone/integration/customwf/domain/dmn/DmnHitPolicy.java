package com.ethiopiaone.integration.customwf.domain.dmn;

/**
 * DMN 1.3 hit policy for a decision table. {@link #PRIORITY} is the legacy
 * spelling of {@link #FIRST} (DMN 1.0/1.1) and is treated identically.
 */
public enum DmnHitPolicy {

    /** All matching rules must produce the same output; different outputs are an error. */
    ANY,
    /** First matching rule wins, in document order. */
    FIRST,
    /** Legacy alias of {@link #FIRST}, evaluated in document order. */
    PRIORITY,
    /** Exactly one rule may match. Zero matches yields no result; several is an error. */
    UNIQUE,
    /** All matching rules are collected into a list. */
    COLLECT,
    /** Number of matching rules per distinct output value. */
    COLLECT_COUNT,
    /** {@link #COLLECT} reduced by the table's aggregation. */
    COLLECT_SUM,
    COLLECT_MIN,
    COLLECT_MAX;

    /** Hit policies whose result is a list rather than a single value. */
    public boolean isCollect() {
        return this == COLLECT || this == COLLECT_COUNT
                || this == COLLECT_SUM || this == COLLECT_MIN || this == COLLECT_MAX;
    }

    /** Hit policies that reduce the collected values through {@link DmnAggregation}. */
    public boolean isAggregatedCollect() {
        return this == COLLECT_SUM || this == COLLECT_MIN || this == COLLECT_MAX;
    }

    public static DmnHitPolicy from(String value) {
        if (value == null || value.isBlank()) {
            return UNIQUE;
        }
        String normalised = value.trim().toUpperCase(java.util.Locale.ROOT);
        if (normalised.startsWith("COLLECT ")) {
            return switch (normalised.substring("COLLECT ".length()).trim()) {
                case "SUM" -> COLLECT_SUM;
                case "MIN" -> COLLECT_MIN;
                case "MAX" -> COLLECT_MAX;
                default -> throw new IllegalArgumentException("Unknown DMN hit policy '" + value + "'");
            };
        }
        // DMN 1.0/1.1 spellings that behave like FIRST.
        if (normalised.equals("ORDERED") || normalised.equals("RULE ORDER")) {
            return FIRST;
        }
        try {
            return valueOf(normalised);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown DMN hit policy '" + value + "'", e);
        }
    }
}

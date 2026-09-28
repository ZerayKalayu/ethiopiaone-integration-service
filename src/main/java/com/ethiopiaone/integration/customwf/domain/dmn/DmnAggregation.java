package com.ethiopiaone.integration.customwf.domain.dmn;

import java.math.BigDecimal;
import java.util.List;

/**
 * Reduction applied to the matching rules of a {@link DmnHitPolicy#isAggregatedCollect()}
 * table. The DMN {@code aggregation} attribute is only meaningful for those hit
 * policies; {@link #NONE} covers the plain {@code COLLECT} case.
 */
public enum DmnAggregation {

    NONE,
    SUM,
    MIN,
    MAX,
    COUNT;

    public static DmnAggregation from(String value) {
        if (value == null || value.isBlank()) {
            return NONE;
        }
        String normalised = value.trim().toUpperCase(java.util.Locale.ROOT);
        try {
            return valueOf(normalised);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown DMN aggregation '" + value + "'", e);
        }
    }

    /**
     * Effective aggregation for a hit policy: the explicit {@code aggregation}
     * attribute wins, otherwise the hit policy implies one. A COLLECT_SUM table
     * without an {@code aggregation} attribute still sums.
     */
    public static DmnAggregation effective(DmnHitPolicy hitPolicy, DmnAggregation declared) {
        if (declared != null && declared != NONE) {
            return declared;
        }
        return switch (hitPolicy) {
            case COLLECT_SUM -> SUM;
            case COLLECT_MIN -> MIN;
            case COLLECT_MAX -> MAX;
            case COLLECT_COUNT -> COUNT;
            default -> NONE;
        };
    }

    public BigDecimal reduce(List<Object> values) {
        List<BigDecimal> numbers = new java.util.ArrayList<>();
        for (Object value : values) {
            if (value instanceof BigDecimal bd) {
                numbers.add(bd);
            } else if (value instanceof Number n) {
                numbers.add(new BigDecimal(n.toString()));
            } else if (value instanceof Boolean b) {
                numbers.add(b ? BigDecimal.ONE : BigDecimal.ZERO);
            }
        }
        return switch (this) {
            case COUNT -> BigDecimal.valueOf(values.size());
            case SUM -> numbers.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            case MIN -> numbers.stream().min(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
            case MAX -> numbers.stream().max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
            case NONE -> numbers.isEmpty() ? BigDecimal.ZERO : numbers.get(0);
        };
    }
}

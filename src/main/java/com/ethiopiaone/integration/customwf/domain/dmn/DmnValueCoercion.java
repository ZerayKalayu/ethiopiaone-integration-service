package com.ethiopiaone.integration.customwf.domain.dmn;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Brings a raw process variable into the type its DMN input clause declares
 * ({@code typeRef}) before unary tests run against it. The custom engine stores
 * variables as JSONB, so a form field submitted as {@code "10000"} arrives as a
 * {@code String} even though the table says {@code typeRef="number"}; without
 * this, every numeric test would silently fail to match.
 *
 * <p>Coercion is best-effort by design: a value that cannot be coerced is passed
 * through unchanged so the unary test yields a non-match rather than an error.
 */
public final class DmnValueCoercion {

    private DmnValueCoercion() {
    }

    public static Object coerce(Object value, String typeRef) {
        if (value == null || typeRef == null || typeRef.isBlank()) {
            return value;
        }
        return switch (typeRef.trim().toLowerCase(Locale.ROOT)) {
            case "number", "integer", "int", "long", "double", "decimal" -> toNumber(value);
            case "string" -> toText(value);
            case "boolean" -> toBoolean(value);
            case "date" -> toDate(value);
            case "date and time", "datetime", "dateandtime" -> toDateTime(value);
            default -> value;
        };
    }

    private static Object toNumber(Object value) {
        if (value instanceof BigDecimal || value instanceof Integer
                || value instanceof Long || value instanceof Short || value instanceof Byte) {
            return value;
        }
        if (value instanceof Double d) {
            if (d.isNaN() || d.isInfinite()) {
                return value;
            }
            return BigDecimal.valueOf(d);
        }
        if (value instanceof Float f) {
            return BigDecimal.valueOf(f.doubleValue());
        }
        if (value instanceof Number n) {
            return new BigDecimal(n.toString());
        }
        if (value instanceof Boolean b) {
            return b ? BigDecimal.ONE : BigDecimal.ZERO;
        }
        if (value instanceof String s && !s.isBlank()) {
            try {
                return new BigDecimal(s.trim());
            } catch (NumberFormatException e) {
                return value;
            }
        }
        return value;
    }

    private static Object toText(Object value) {
        if (value instanceof String) {
            return value;
        }
        if (value instanceof BigDecimal bd) {
            return bd.stripTrailingZeros().toPlainString();
        }
        return value;
    }

    private static Object toBoolean(Object value) {
        if (value instanceof Boolean) {
            return value;
        }
        if (value instanceof String s) {
            if ("true".equalsIgnoreCase(s.trim())) {
                return Boolean.TRUE;
            }
            if ("false".equalsIgnoreCase(s.trim())) {
                return Boolean.FALSE;
            }
        }
        return value;
    }

    private static Object toDate(Object value) {
        if (value instanceof LocalDate) {
            return value;
        }
        if (value instanceof String s && !s.isBlank()) {
            try {
                return LocalDate.parse(s.trim().substring(0, Math.min(10, s.trim().length())));
            } catch (RuntimeException e) {
                return value;
            }
        }
        return value;
    }

    private static Object toDateTime(Object value) {
        if (value instanceof LocalDateTime) {
            return value;
        }
        if (value instanceof String s && !s.isBlank()) {
            try {
                return LocalDateTime.parse(s.trim().replace(' ', 'T'));
            } catch (RuntimeException e) {
                return toDate(value);
            }
        }
        return value;
    }
}

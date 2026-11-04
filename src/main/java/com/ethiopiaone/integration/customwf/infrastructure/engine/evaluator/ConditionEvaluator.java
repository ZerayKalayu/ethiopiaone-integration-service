package com.ethiopiaone.integration.customwf.infrastructure.engine.evaluator;

import java.math.BigDecimal;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimal FEEL-lite evaluator for exclusive-gateway conditions. Supports the
 * syntax used in existing BPMNs: optional {@code =} prefix, unary comparisons
 * ({@code > >= < <= = !=}), boolean values, quoted strings and numbers,
 * combined with lowercase {@code and}/{@code or}. Unknown variables evaluate
 * as null -> comparisons are false except {@code !=} (true) to avoid accidental
 * deadlocks from missing variables.
 */
public final class ConditionEvaluator {

    private static final Pattern SIMPLE = Pattern.compile(
            "^\\s*=\\s*(.*)$", Pattern.DOTALL);

    private static final Pattern TERM = Pattern.compile(
            "^\\s*(\\w+)\\s*(>=|<=|!=|=|>|<)?\\s*(.*?)\\s*$");

    private ConditionEvaluator() {
    }

public static boolean evaluate(String expression, Map<String, Object> variables) {
        if (expression == null || expression.isBlank()) {
            return true;
        }
        String expr = expression.trim();
        // True-way: condition that's already a plain boolean variable name.
        Matcher simple = SIMPLE.matcher(expr);
        if (simple.matches()) {
            expr = simple.group(1).trim();
        }
        // Build evaluation context: top-level + formData fields (top-level wins)
        Map<String, Object> ctx = new java.util.HashMap<>(variables == null ? java.util.Map.of() : variables);
        Object formData = ctx.get("formData");
        if (formData instanceof Map<?, ?> fd) {
            for (Map.Entry<?, ?> entry : fd.entrySet()) {
                if (entry.getKey() != null && !ctx.containsKey(String.valueOf(entry.getKey()))) {
                    ctx.put(String.valueOf(entry.getKey()), entry.getValue());
                }
            }
        }
        return evaluateOr(expr, ctx);
    }

    private static boolean evaluateOr(String expr, Map<String, Object> variables) {
        String[] parts = expr.split("\\s+or\\s+");
        for (String part : parts) {
            if (evaluateAnd(part, variables)) {
                return true;
            }
        }
        return false;
    }

    private static boolean evaluateAnd(String expr, Map<String, Object> variables) {
        String[] parts = expr.split("\\s+and\\s+");
        for (String part : parts) {
            if (!evaluateTerm(part, variables)) {
                return false;
            }
        }
        return true;
    }

    private static boolean evaluateTerm(String term, Map<String, Object> variables) {
        String t = term.trim();

        // Whole-expression boolean literal / variable reference: e.g. "true",
        // "approved", "=approved".
        if (!t.contains(" ") && !t.contains(">") && !t.contains("<") && !t.contains("=")) {
            Object v = resolveName(t, variables);
            if (v == null) {
                if ("true".equalsIgnoreCase(t)) return true;
                if ("false".equalsIgnoreCase(t)) return false;
                throw new IllegalArgumentException("Gateway condition variable '" + t + "' is not set. Variables available: " + variableNames(variables));
            }
            if (v instanceof Boolean) {
                return (Boolean) v;
            }
            String s = String.valueOf(v).trim();
            if ("true".equalsIgnoreCase(s)) return true;
            if ("false".equalsIgnoreCase(s)) return false;
            throw new IllegalArgumentException("Gateway condition variable '" + t + "' has non-boolean value");
        }

        Matcher m = TERM.matcher(t);
        if (!m.matches()) {
            return false;
        }
        String name = m.group(1);
        String op = m.group(2);
        String rawRight = m.group(3).trim();

        if (op == null) {
            // bare truthiness: "=approved"
            Object v = resolveName(name, variables);
            if (v == null) {
                throw new IllegalArgumentException("Gateway condition variable '" + name + "' is not set. Variables available: " + variableNames(variables));
            }
            if (v instanceof Boolean) {
                return (Boolean) v;
            }
            String s = String.valueOf(v).trim();
            if ("true".equalsIgnoreCase(s)) return true;
            if ("false".equalsIgnoreCase(s)) return false;
            throw new IllegalArgumentException("Gateway condition variable '" + name + "' has non-boolean value");
        }

        Object left = resolveName(name, variables);
        if (left == null && !variables.containsKey(name) && !isLiteral(name)) {
            throw new IllegalArgumentException("Gateway condition variable '" + name + "' is not set. Variables available: " + variableNames(variables));
        }

        // Special case: right side is a bare identifier (variable == variable).
        Object right;
        if (rawRight.isEmpty()) {
            right = true;
        } else if ("true".equalsIgnoreCase(rawRight) || "false".equalsIgnoreCase(rawRight)) {
            right = Boolean.parseBoolean(rawRight);
        } else if (rawRight.startsWith("\"") && rawRight.endsWith("\"")) {
            right = rawRight.substring(1, rawRight.length() - 1);
        } else if (isNumber(rawRight)) {
            right = new BigDecimal(rawRight);
        } else if (variables.containsKey(rawRight)) {
            right = resolveName(rawRight, variables);
        } else {
            // might be missing variable
            right = resolveName(rawRight, variables);
            if (right == null && !"true".equalsIgnoreCase(rawRight) && !"false".equalsIgnoreCase(rawRight)) {
                throw new IllegalArgumentException("Gateway condition variable '" + rawRight + "' is not set. Variables available: " + variableNames(variables));
            }
        }

        return compare(left, op, right);
    }

    private static boolean compare(Object left, String op, Object right) {
        if (left == null && right == null) {
            return "=".equals(op) || "!=".equals(op);
        }
        if (left == null) {
            return "!=".equals(op);
        }
        if (right == null) {
            return "!=".equals(op);
        }

        if (left instanceof Boolean && right instanceof Boolean) {
            return switch (op) {
                case "=" -> left.equals(right);
                case "!=" -> !left.equals(right);
                default -> false;
            };
        }

        if (left instanceof String || right instanceof String) {
            String l = String.valueOf(left);
            String r = String.valueOf(right);
            return switch (op) {
                case "=" -> l.equals(r);
                case "!=" -> !l.equals(r);
                default -> false;
            };
        }

        if (left instanceof Number && right instanceof Number) {
            BigDecimal l = new BigDecimal(left.toString());
            BigDecimal r = new BigDecimal(right.toString());
            return switch (op) {
                case ">" -> l.compareTo(r) > 0;
                case ">=" -> l.compareTo(r) >= 0;
                case "<" -> l.compareTo(r) < 0;
                case "<=" -> l.compareTo(r) <= 0;
                case "=" -> l.compareTo(r) == 0;
                case "!=" -> l.compareTo(r) != 0;
                default -> false;
            };
        }

        return false;
    }

    private static Object resolveName(String name, Map<String, Object> variables) {
        Object v = variables.get(name);
        // "true"/"false" literal as var name; otherwise null.
        if (v == null && !variables.containsKey(name)) {
            return "true".equalsIgnoreCase(name) ? Boolean.TRUE
                    : "false".equalsIgnoreCase(name) ? Boolean.FALSE : null;
        }
        return v;
    }

    private static boolean isLiteral(String name) {
        if (name == null) return false;
        if ("true".equalsIgnoreCase(name) || "false".equalsIgnoreCase(name)) return true;
        if (name.startsWith("\"") && name.endsWith("\"")) return true;
        return isNumber(name);
    }

    private static String variableNames(Map<String, Object> variables) {
        if (variables == null || variables.isEmpty()) return "[]";
        java.util.List<String> names = new java.util.ArrayList<>(variables.keySet());
        java.util.Collections.sort(names);
        // Filter sensitive
        java.util.List<String> safe = new java.util.ArrayList<>();
        for (String n : names) {
            String lower = n.toLowerCase();
            if (lower.contains("fullname") || lower.contains("dateofbirth") || lower.contains("phonenumber") || lower.contains("email")) continue;
            safe.add(n);
        }
        return safe.toString();
    }
}
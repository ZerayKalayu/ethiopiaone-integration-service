package com.ethiopiaone.integration.customwf.infrastructure.engine.dmn;

import com.ethiopiaone.integration.customwf.application.port.out.FeelEvaluator;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnEvaluationException;
import org.camunda.feel.FeelEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@link FeelEvaluator} backed by {@code org.camunda.feel:feel-engine} — the
 * reference DMN 1.3 FEEL implementation, and the same engine the Camunda DMN
 * engine uses, so authored tables behave identically on both paths.
 *
 * <p>Two deliberate deviations from a raw {@code FeelEngine} call, both closing
 * gaps in the engine's unary-test parser:
 * <ul>
 *   <li>a top-level comma list containing a bare {@code -} is split and
 *       short-circuited here, because {@code "corporation", -} is valid DMN but
 *       fails to parse upstream;</li>
 *   <li>a <em>parse</em> failure is an error (the table is malformed) while an
 *       <em>evaluation</em> failure is a non-match (the value simply does not
 *       satisfy the test). Distinguishing them keeps a type mismatch from
 *       failing the whole decision.</li>
 * </ul>
 *
 * <p>The engine caches parsed expressions in mutable state, so one instance is
 * held per thread rather than shared.
 */
@Component
public class FeelScalaEvaluator implements FeelEvaluator {

    private static final Logger log = LoggerFactory.getLogger(FeelScalaEvaluator.class);

    private static final String CELL_INPUT = "cellInput";
    private static final String PARSE_FAILURE = "failed to parse expression";

    private final ThreadLocal<FeelEngine> engine = ThreadLocal.withInitial(
            () -> new FeelEngine.Builder().build());

    @Override
    public Object evaluateExpression(String expression, Map<String, Object> context) {
        if (expression == null || expression.isBlank()) {
            return null;
        }
        String expr = expression.trim();
        scala.util.Either<?, Object> result;
        try {
            result = engine.get().evalExpression(expr, context == null ? Map.of() : context);
        } catch (RuntimeException e) {
            throw new DmnEvaluationException("FEEL expression '" + expr + "' failed to evaluate: " + e.getMessage(), e);
        }
        if (result instanceof scala.util.Right<?, ?> right) {
            return right.value();
        }
        throw failure(expr, result);
    }

    @Override
    public boolean matchesUnaryTest(String unaryTest, Object cellInput, Map<String, Object> context) {
        if (unaryTest == null || unaryTest.isBlank() || "-".equals(unaryTest.trim())) {
            return true;
        }
        String test = unaryTest.trim();
        Map<String, Object> scope = new LinkedHashMap<>(context == null ? Map.of() : context);
        scope.put(CELL_INPUT, cellInput);

        // "corporation", -  ->  matches on the first element alone
        if (hasTopLevelDash(test)) {
            return matchesAnyAlternative(test, scope);
        }

        scala.util.Either<?, Object> result;
        try {
            result = engine.get().evalUnaryTests(test, scope);
        } catch (RuntimeException e) {
            throw new DmnEvaluationException("Unary test '" + test + "' could not be evaluated: " + e.getMessage(), e);
        }
        if (result instanceof scala.util.Right<?, ?> right) {
            return toBoolean(right.value(), test);
        }
        Failure failure = Failure.of(result);
        if (failure.isParseFailure()) {
            throw new DmnEvaluationException("Unary test '" + test + "' is not valid DMN: " + failure.message());
        }
        // A value that cannot be compared against the test is simply a non-match.
        log.debug("Unary test '{}' did not evaluate ({}); treating as no-match", test, failure.message());
        return false;
    }

    /**
     * Evaluates a comma-separated list of unary tests, OR-ing the results. A
     * {@code -} element short-circuits to {@code true} (it matches anything).
     */
    private boolean matchesAnyAlternative(String test, Map<String, Object> scope) {
        for (String alternative : splitTopLevel(test)) {
            String candidate = alternative.trim();
            if (candidate.isEmpty()) {
                continue;
            }
            if ("-".equals(candidate) || matchesUnaryTest(candidate, scope.get(CELL_INPUT), scope)) {
                return true;
            }
        }
        return false;
    }

    /**
     * FEEL is truthy for any non-null, non-false value, but a unary test that
     * yields a non-boolean is a malformed table, so it is rejected rather than
     * silently coerced.
     */
    private boolean toBoolean(Object value, String test) {
        if (value instanceof Boolean b) {
            return b;
        }
        if (value == null) {
            return false;
        }
        if (value instanceof List<?> list) {
            return !list.isEmpty();
        }
        throw new DmnEvaluationException(
                "Unary test '" + test + "' evaluated to " + value.getClass().getSimpleName()
                        + " instead of a boolean");
    }

    private DmnEvaluationException failure(String expression, scala.util.Either<?, Object> result) {
        return new DmnEvaluationException(
                "FEEL expression '" + expression + "' failed: " + Failure.of(result).message());
    }

    private boolean hasTopLevelDash(String test) {
        if (test.indexOf('-') < 0) {
            return false;
        }
        for (String part : splitTopLevel(test)) {
            if ("-".equals(part.trim())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Splits on commas that are not inside a string literal, a list or a
     * function argument list — so {@code list contains([1,2,3],2)} stays intact.
     */
    static List<String> splitTopLevel(String text) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;
        boolean inString = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inString) {
                current.append(c);
                if (c == '"' && (i == 0 || text.charAt(i - 1) != '\\')) {
                    inString = false;
                }
                continue;
            }
            switch (c) {
                case '"' -> {
                    inString = true;
                    current.append(c);
                }
                case '(', '[', '{' -> {
                    depth++;
                    current.append(c);
                }
                case ')', ']', '}' -> {
                    depth--;
                    current.append(c);
                }
                case ',' -> {
                    if (depth == 0) {
                        parts.add(current.toString());
                        current.setLength(0);
                    } else {
                        current.append(c);
                    }
                }
                default -> current.append(c);
            }
        }
        parts.add(current.toString());
        return parts;
    }

    /** Reads the failure message out of the Scala {@code Either} without the deprecated accessors. */
    private record Failure(String message) {

        static Failure of(scala.util.Either<?, ?> either) {
            if (either instanceof scala.util.Left<?, ?> left) {
                Object value = left.value();
                String text = value == null ? "unknown FEEL failure"
                        : (value instanceof org.camunda.feel.FeelEngine.Failure f ? f.message() : value.toString());
                return new Failure(text);
            }
            return new Failure("unknown FEEL failure");
        }

        boolean isParseFailure() {
            return message != null && message.contains(PARSE_FAILURE);
        }
    }
}

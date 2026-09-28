package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.dmn.DmnEvaluationException;

import java.util.Map;

/**
 * Outbound port onto a FEEL interpreter. Keeps the DMN kernel independent of the
 * Scala-based {@code org.camunda.feel} engine so the domain can be unit-tested
 * with a plain in-memory double.
 */
public interface FeelEvaluator {

    /**
     * Evaluates a FEEL expression against {@code context} and returns the result
     * (any FEEL type; a missing variable yields {@code null}).
     *
     * @throws DmnEvaluationException if the expression will not parse or fails
     */
    Object evaluateExpression(String expression, Map<String, Object> context);

    /**
     * Evaluates a DMN unary test (the content of an {@code <inputEntry>}) against
     * the column value, exposed to the test as {@code cellInput}. Implementations
     * must return {@code false} — never throw — for a syntactically valid test
     * that does not match, including a type mismatch such as
     * {@code > 100000} against a non-numeric value.
     *
     * @throws DmnEvaluationException only if the test is not valid DMN at all
     */
    boolean matchesUnaryTest(String unaryTest, Object cellInput, Map<String, Object> context);
}

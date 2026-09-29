package com.ethiopiaone.integration.customwf.domain.model;

import java.util.List;

/**
 * The publish gate's verdict on one package: everything that must be fixed
 * ({@code errors}) and everything worth knowing ({@code warnings}).
 *
 * <p>Split rather than a flat list because the two are not the same kind of
 * statement. An error means the package cannot run: a DMN input with no source,
 * a decision id no attached graph declares, a user task nobody can claim, a
 * service-task topic no handler serves, a {@code FORM_FIELD} binding naming a
 * form field that does not exist. A warning is a question the descriptor cannot
 * answer - a gateway branches on a variable it cannot see anything producing -
 * which is a modelling smell, not a broken model.</p>
 *
 * <p>Errors block {@code POST /api/v1/packages/{id}/publish}; warnings never do.
 * This is Platform Rule 4 applied to the package table: catch it at publish
 * time, where the package's own DMN set and bindings are already known, rather
 * than as an incident on the first instance that reaches the broken node.</p>
 */
public record ValidationReport(List<Finding> errors, List<Finding> warnings) {

    public ValidationReport {
        errors = errors == null ? List.of() : List.copyOf(errors);
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
    }

    public static ValidationReport empty() {
        return new ValidationReport(List.of(), List.of());
    }

    /** The publish gate reads exactly this. */
    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    /** Convenience for callers that only want to know whether the gate is shut. */
    public boolean isValid() {
        return errors.isEmpty();
    }

    /**
     * One finding.
     *
     * @param code    stable machine-readable identifier, so a client can react
     *                to a class of problem without string-matching a sentence
     * @param subject the thing the finding is about: a task element id, a
     *                {@code decisionId#inputName}, a service-task topic, or a
     *                process variable name. Always names the offending object.
     * @param message the human sentence, carrying the same names in prose
     */
    public record Finding(String code, String subject, String message) {
    }
}

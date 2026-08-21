// domain/exception/CitizenApplicationValidationException.java
package com.ethiopiaone.integration.domain.exception;

import java.util.List;

public class CitizenApplicationValidationException extends RuntimeException {

    private final List<String> violations;

    public CitizenApplicationValidationException(List<String> violations) {
        super("Citizen application validation failed: "
                + violations.size() + " error(s)");
        this.violations = violations;
    }

    public List<String> getViolations() {
        return violations;
    }
}
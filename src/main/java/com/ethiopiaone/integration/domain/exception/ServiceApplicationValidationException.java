// domain/exception/ServiceApplicationValidationException.java
package com.ethiopiaone.integration.domain.exception;

import java.util.List;

public class ServiceApplicationValidationException extends RuntimeException {

    private final List<String> violations;

    public ServiceApplicationValidationException(List<String> violations) {
        super("Service application validation failed: "
                + violations.size() + " error(s)");
        this.violations = violations;
    }

    public List<String> getViolations() {
        return violations;
    }
}
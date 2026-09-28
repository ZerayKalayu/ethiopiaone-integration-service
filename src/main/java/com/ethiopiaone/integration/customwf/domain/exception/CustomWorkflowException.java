package com.ethiopiaone.integration.customwf.domain.exception;

/**
 * Raised on any custom-engine error (unknown element/flow, gateway without a
 * matching branch, inactive definition, ...). Caught by the REST adapter.
 */
public class CustomWorkflowException extends RuntimeException {

    public CustomWorkflowException(String message) {
        super(message);
    }

    public CustomWorkflowException(String message, Throwable cause) {
        super(message, cause);
    }
}
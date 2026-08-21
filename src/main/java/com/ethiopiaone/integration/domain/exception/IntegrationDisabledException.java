package com.ethiopiaone.integration.domain.exception;


import java.util.UUID;
// domain/exception/IntegrationDisabledException.java
public class IntegrationDisabledException extends RuntimeException {
    public IntegrationDisabledException(String message) { super(message); }
}
/*public class IntegrationDisabledException extends RuntimeException {

    public IntegrationDisabledException(String serviceName) {
        super("Integration is disabled for service: " + serviceName);
    }
}*/


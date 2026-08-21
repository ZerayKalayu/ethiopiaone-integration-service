// domain/exception/ServiceRequestNotFoundException.java

package com.ethiopiaone.integration.domain.exception;

import java.util.UUID;


public class ServiceRequestNotFoundException extends RuntimeException {
    public ServiceRequestNotFoundException(String message) { super(message); }
}

/*
public class ServiceRequestNotFoundException extends RuntimeException {

    public ServiceRequestNotFoundException(UUID requestId) {
        super("Service request not found: " + requestId);
    }

    public ServiceRequestNotFoundException(String message) {
        super(message);
    }
}*/

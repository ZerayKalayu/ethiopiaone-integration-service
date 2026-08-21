package com.ethiopiaone.integration.domain.exception;

// domain/exception/ServiceNotActiveException.java

public class ServiceNotActiveException extends RuntimeException {
    public ServiceNotActiveException(String message) { super(message); }
}
/*
public class ServiceNotActiveException extends RuntimeException {

    public ServiceNotActiveException(String serviceCode) {
        super("Service is not active: " + serviceCode);
    }
}*/

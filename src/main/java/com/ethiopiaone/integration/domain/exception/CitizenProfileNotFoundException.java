// domain/exception/CitizenProfileNotFoundException.java

package com.ethiopiaone.integration.domain.exception;

import java.util.UUID;

public class CitizenProfileNotFoundException extends RuntimeException {
    public CitizenProfileNotFoundException(String message) { super(message); }
}

/*
public class CitizenProfileNotFoundException extends RuntimeException {

    public CitizenProfileNotFoundException(UUID citizenProfileId) {
        super("Citizen profile not found: " + citizenProfileId);
    }

    public CitizenProfileNotFoundException(String message) {
        super(message);
    }
}*/

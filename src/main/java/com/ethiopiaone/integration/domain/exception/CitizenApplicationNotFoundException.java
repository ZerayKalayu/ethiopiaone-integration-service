package com.ethiopiaone.integration.domain.exception;

import java.util.UUID;

public class CitizenApplicationNotFoundException extends RuntimeException {

    public CitizenApplicationNotFoundException(UUID applicationId) {
        super("Citizen application not found: " + applicationId);
    }

    public CitizenApplicationNotFoundException(String applicationNumber) {
        super("Citizen application not found: " + applicationNumber);
    }
}
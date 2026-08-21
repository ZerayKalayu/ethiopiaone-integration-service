/*
package com.ethiopiaone.integration.application.service;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class CallbackRegistry {

    private final Map<UUID, String> callbacks = new ConcurrentHashMap<>();

    public void register(UUID applicationNumber, String callbackUrl) {
        callbacks.put(applicationNumber, callbackUrl);
    }

    public UUID get(UUID applicationNumber) {
        return callbacks.get(applicationNumber);
    }

    public void remove(UUID applicationNumber) {
        callbacks.remove(applicationNumber);
    }
}*/

package com.ethiopiaone.integration.customwf.infrastructure.engine.handler;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfEventNotifier;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstanceEvent;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfTokenEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Deliver token events to subscribed SSE emitters (green-token animation).
 * Kept asynchronous so a slow UI subscriber never blocks the token engine.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CustomWfEventNotifierImpl implements CustomWfEventNotifier {

    private final ObjectMapper objectMapper;
    private final Map<String, java.util.Set<org.springframework.web.servlet.mvc.method.annotation.SseEmitter>> subscribers =
            new ConcurrentHashMap<>();

    @Override
    public void subscribe(String instanceKey, org.springframework.web.servlet.mvc.method.annotation.SseEmitter emitter) {
        subscribers.computeIfAbsent(instanceKey, k -> ConcurrentHashMap.newKeySet()).add(emitter);
        emitter.onCompletion(() -> unsubscribe(instanceKey, emitter));
        emitter.onTimeout(() -> unsubscribe(instanceKey, emitter));
    }

    private void unsubscribe(String instanceKey, org.springframework.web.servlet.mvc.method.annotation.SseEmitter emitter) {
        java.util.Set<org.springframework.web.servlet.mvc.method.annotation.SseEmitter> s = subscribers.get(instanceKey);
        if (s != null) {
            s.remove(emitter);
            if (s.isEmpty()) {
                subscribers.remove(instanceKey);
            }
        }
    }

    @Async
    @Override
    public void publish(CustomWfTokenEvent event) {
        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (Exception ex) {
            log.warn("Custom engine: failed to serialize token event: {}", ex.getMessage());
            return;
        }
        broadcast(event.instanceKey(), "token", payload);
    }

    @Async
    @Override
    public void publishInstance(CustomWfInstanceEvent event) {
        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (Exception ex) {
            log.warn("Custom engine: failed to serialize instance event: {}", ex.getMessage());
            return;
        }
        broadcast(event.instanceKey(), "instance", payload);
    }

    private void broadcast(String instanceKey, String eventName, String payload) {
        java.util.Set<org.springframework.web.servlet.mvc.method.annotation.SseEmitter> s =
                subscribers.get(instanceKey);
        if (s == null || s.isEmpty()) {
            return;
        }
        for (org.springframework.web.servlet.mvc.method.annotation.SseEmitter e : s) {
            try {
                e.send(org.springframework.web.servlet.mvc.method.annotation.SseEmitter.event()
                        .name(eventName)
                        .data(payload));
            } catch (Exception ex) {
                e.completeWithError(ex);
                unsubscribe(instanceKey, e);
            }
        }
    }
}
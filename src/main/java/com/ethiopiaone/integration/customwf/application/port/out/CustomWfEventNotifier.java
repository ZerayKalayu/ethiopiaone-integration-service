package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstanceEvent;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfTokenEvent;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Emits token + instance lifecycle events so the UI can animate tokens (green)
 * and show Operate-style instance state transitions on a rendered diagram. The
 * underlying tables are the durable source of truth; this port is the live push
 * channel (SSE).
 */
public interface CustomWfEventNotifier {

    void publish(CustomWfTokenEvent event);

    void publishInstance(CustomWfInstanceEvent event);

    /**
     * Registers an SSE emitter for live token events of a given instance.
     */
    void subscribe(String instanceKey, SseEmitter emitter);
}
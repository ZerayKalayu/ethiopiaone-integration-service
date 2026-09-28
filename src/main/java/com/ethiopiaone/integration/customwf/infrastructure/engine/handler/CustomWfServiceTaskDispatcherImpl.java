package com.ethiopiaone.integration.customwf.infrastructure.engine.handler;

import com.ethiopiaone.integration.customwf.application.port.out.CustomServiceTaskHandler;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfServiceTaskDispatcher;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Resolves a service-task topic to a registered {@link CustomServiceTaskHandler}
 * and runs it, merging returned variables into the process.
 */
@Component
@RequiredArgsConstructor
public class CustomWfServiceTaskDispatcherImpl implements CustomWfServiceTaskDispatcher {

    private final List<CustomServiceTaskHandler> handlers;

    @Override
    public Map<String, Object> dispatch(String instanceKey, String elementId, String taskTopic,
                                        Map<String, Object> variables, Map<String, String> customHeaders) {
        if (taskTopic == null || taskTopic.isBlank()) {
            throw new CustomWorkflowException("Service task '" + elementId + "' has no topic");
        }
        Map<String, String> headers = customHeaders == null ? Map.of() : customHeaders;
        for (CustomServiceTaskHandler h : handlers) {
            if (h.supports(taskTopic)) {
                return h.execute(taskTopic, instanceKey, elementId, variables, headers);
            }
        }
        throw new CustomWorkflowException("No service-task handler supports topic '" + taskTopic + "'");
    }
}
package com.ethiopiaone.integration.customwf.application.port.out;

import java.util.Map;

/**
 * Route a service-task topic to a handler and return variables to merge back
 * into the process instance.
 */
public interface CustomWfServiceTaskDispatcher {

    Map<String, Object> dispatch(String instanceKey, String elementId, String taskTopic,
                                 Map<String, Object> variables, Map<String, String> customHeaders);
}
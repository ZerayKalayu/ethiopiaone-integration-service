package com.ethiopiaone.integration.customwf.application.port.out;

import java.util.Map;

/**
 * Executes a custom-engine service task without human involvement.
 * Deliberately Camunda-free: receives process variables and returns
 * new/changed variables, mirroring the existing ServiceTaskHandler pattern.
 */
public interface CustomServiceTaskHandler {

    boolean supports(String taskTopic);

    Map<String, Object> execute(String taskTopic, String instanceKey, String elementId,
                                Map<String, Object> variables, Map<String, String> customHeaders);
}
package com.ethiopiaone.integration.customwf.infrastructure.engine.handler;

import com.ethiopiaone.integration.customwf.application.port.out.CustomServiceTaskHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Camunda-free twin of {@code SimulationServiceTaskHandler}. Completes the same
 * simulated topics so existing processes can run on the custom engine without
 * any external integration (tax/bg checks pass, generators emit ids, ...).
 */
@Slf4j
@Component
public class CustomSimulationServiceTaskHandler implements CustomServiceTaskHandler {

    private static final Set<String> SIMULATED_TOPICS = Set.of(
            "app-validator",
            "sole-prop-processor",
            "corp-processor",
            "partnership-processor",
            "tax-checker",
            "bg-checker",
            "cert-generator",
            "registry-api",
            "doc-generator",
            "echo"
    );

    @Override
    public boolean supports(String taskTopic) {
        return SIMULATED_TOPICS.contains(taskTopic);
    }

    @Override
    public Map<String, Object> execute(String taskTopic, String instanceKey, String elementId,
                                       Map<String, Object> variables, Map<String, String> customHeaders) {
        log.info("Custom engine: simulating service task topic '{}' at {} (instance {})", taskTopic, elementId, instanceKey);
        return switch (taskTopic) {
            case "tax-checker" -> Map.of("taxCleared", true);
            case "bg-checker" -> Map.of("backgroundCleared", true);
            case "app-validator" -> Map.of("validated", true);
            case "sole-prop-processor", "corp-processor", "partnership-processor" ->
                    Map.of("processingDone", true, "processedType", taskTopic);
            case "cert-generator" ->
                    Map.of("certificateNumber", "CERT-" + Math.abs(instanceKey.hashCode() % 100000));
            case "registry-api" ->
                    Map.of("registrationNumber", "REG-" + Math.abs(instanceKey.hashCode() % 100000));
            default -> Map.of();
        };
    }
}
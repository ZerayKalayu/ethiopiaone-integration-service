package com.ethiopiaone.integration.infrastructure.workflow.camunda;

import com.ethiopiaone.integration.application.port.out.ServiceTaskHandler;
import io.camunda.zeebe.client.api.response.ActivatedJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * Stand-in handler for service-task job types that have no real integration yet
 * (e.g. the business-registration pilot process). Each supported job type simply
 * completes as a success and injects a conservative default variable so any
 * downstream gateways keep a defined value. The {@code send-email} type is
 * intentionally excluded — it is owned by {@link SendApplicationEmailHandler}.
 */
@Slf4j
@Component
public class SimulationServiceTaskHandler implements ServiceTaskHandler {

    private static final Set<String> SIMULATED_TYPES = Set.of(
            "app-validator",
            "sole-prop-processor",
            "corp-processor",
            "partnership-processor",
            "tax-checker",
            "bg-checker",
            "cert-generator",
            "registry-api",
            "doc-generator"
    );

    @Override
    public boolean supports(String jobType) {
        return SIMULATED_TYPES.contains(jobType);
    }

    @Override
    public Map<String, Object> execute(ActivatedJob job) {
        String type = job.getType();
        log.info("Simulating service task jobType='{}' (jobKey={})", type, job.getKey());

        switch (type) {
            case "tax-checker":
                return Map.of("taxCleared", true);
            case "bg-checker":
                return Map.of("backgroundCleared", true);
            case "cert-generator":
                return Map.of("certificateNumber", "CERT-" + job.getKey() % 100000);
            case "registry-api":
                return Map.of("registrationNumber", "REG-" + job.getKey() % 100000);
            case "doc-generator":
                return Map.of("rejectionLetterGenerated", true);
            default:
                // Validators, processors and checkers pass by default.
                return Map.of(type.replace("-", "") + "Passed", true);
        }
    }
}

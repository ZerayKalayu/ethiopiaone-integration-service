package com.ethiopiaone.integration.infrastructure.workflow.camunda;

import com.ethiopiaone.integration.application.port.out.ServiceTaskHandler;
import io.camunda.zeebe.client.api.response.ActivatedJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * Additive stand-in handler for the Tax Collection process service-task job
 * types (tax-intake, tax-assessor, tax-review, tax-payment). These have no
 * real integration yet, so each simply completes as a success and injects a
 * conservative default variable so downstream gateways keep a defined value.
 * Implemented as a separate component so the existing
 * {@link SimulationServiceTaskHandler} list is left untouched.
 */
@Slf4j
@Component
public class TaxCollectionSimulationHandler implements ServiceTaskHandler {

    private static final Set<String> SIMULATED_TYPES = Set.of(
            "tax-intake",
            "tax-assessor",
            "tax-review",
            "tax-payment"
    );

    @Override
    public boolean supports(String jobType) {
        return SIMULATED_TYPES.contains(jobType);
    }

    @Override
    public Map<String, Object> execute(ActivatedJob job) {
        String type = job.getType();
        log.info("Simulating tax service task jobType='{}' (jobKey={})", type, job.getKey());

        switch (type) {
            case "tax-assessor":
                return Map.of("taxLiability", 100000, "assessmentCompleted", true);
            default:
                return Map.of(type.replace("-", "") + "Passed", true);
        }
    }
}

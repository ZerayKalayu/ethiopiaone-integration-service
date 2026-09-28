package com.ethiopiaone.integration.application.port.out;

import io.camunda.zeebe.client.api.response.ActivatedJob;

import java.util.Map;

/**
 * Executes a Zeebe service task (job) without human involvement. Implementations
 * decide whether they support a given job type and what variables the process
 * should receive after execution.
 */
public interface ServiceTaskHandler {

    boolean supports(String jobType);

    Map<String, Object> execute(ActivatedJob job);
}

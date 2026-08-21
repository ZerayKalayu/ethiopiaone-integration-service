package com.ethiopiaone.integration.infrastructure.workflow.camunda;

import com.ethiopiaone.integration.application.port.out.ServiceTaskHandler;
import com.ethiopiaone.integration.application.service.workflow.WorkflowProperties;
import io.camunda.zeebe.client.ZeebeClient;
import io.camunda.zeebe.client.api.response.ActivatedJob;
import io.camunda.zeebe.client.api.worker.JobWorker;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Registers a Zeebe job worker per configured service-task job type. When a
 * process model contains a service task (zeebe:taskDefinition type=...), the
 * worker is activated automatically and, after executing any matching
 * {@link ServiceTaskHandler}, completes the job — no human involvement.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ServiceTaskJobWorker {

    private final ZeebeClient zeebeClient;
    private final WorkflowProperties workflowProperties;
    private final List<ServiceTaskHandler> handlers;
    private final List<JobWorker> workers = new ArrayList<>();

    @jakarta.annotation.PostConstruct
    public void registerWorkers() {
        for (WorkflowProperties.JobWorkerBinding binding : workflowProperties.getJobWorkers()) {
            if (binding.getJobType() == null || binding.getJobType().isBlank()) {
                continue;
            }

            JobWorker worker = zeebeClient.newWorker()
                    .jobType(binding.getJobType())
                    .handler(this::handle)
                    .name("ethiopiaone-service-task")
                    .maxJobsActive(binding.getMaxJobsActive() != null
                            ? binding.getMaxJobsActive() : 5)
                    .open();

            workers.add(worker);
            log.info("Registered job worker for jobType='{}'", binding.getJobType());
        }
    }

    @PreDestroy
    public void stopWorkers() {
        workers.forEach(JobWorker::close);
        workers.clear();
    }

    private void handle(io.camunda.zeebe.client.api.worker.JobClient client, ActivatedJob job) {
        Map<String, Object> result = Map.of();
        for (ServiceTaskHandler handler : handlers) {
            if (handler.supports(job.getType())) {
                result = handler.execute(job);
                break;
            }
        }
        log.info("Executing service task jobType='{}' jobKey={} (result variables={})",
                job.getType(), job.getKey(), result.keySet());

        client.newCompleteCommand(job.getKey())
                .variables(result)
                .send()
                .join();
    }
}

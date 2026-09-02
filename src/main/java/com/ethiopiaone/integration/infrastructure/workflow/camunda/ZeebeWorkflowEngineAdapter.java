package com.ethiopiaone.integration.infrastructure.workflow.camunda;

import com.ethiopiaone.integration.application.port.out.WorkflowEngine;
import com.ethiopiaone.integration.domain.model.DeployedWorkflowDefinition;
import com.ethiopiaone.integration.domain.model.EngineIncident;
import com.ethiopiaone.integration.domain.model.EngineUserTask;
import com.ethiopiaone.integration.domain.model.StartedWorkflowInstance;
import io.camunda.zeebe.client.ZeebeClient;
import io.camunda.zeebe.client.api.command.ClientException;
import io.camunda.zeebe.client.api.response.Decision;
import io.camunda.zeebe.client.api.response.DeploymentEvent;
import io.camunda.zeebe.client.api.response.Process;
import io.camunda.zeebe.client.api.response.ProcessInstanceEvent;
import io.camunda.zeebe.client.api.search.response.Incident;
import io.camunda.zeebe.client.api.search.response.SearchQueryResponse;
import io.camunda.zeebe.client.api.search.response.UserTask;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Camunda Zeebe (8.6) implementation of the {@link WorkflowEngine} port.
 * The {@link ZeebeClient} bean is auto-configured by the Camunda Spring SDK
 * from the {@code zeebe.client.*} properties.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ZeebeWorkflowEngineAdapter implements WorkflowEngine {

    private final ZeebeClient zeebeClient;

    @Override
    public DeployedWorkflowDefinition deploy(byte[] resourceBytes, String resourceName) {
        DeploymentEvent event = zeebeClient.newDeployResourceCommand()
                .addResourceBytes(resourceBytes, resourceName)
                .send()
                .join();

        if (!event.getProcesses().isEmpty()) {
            Process process = event.getProcesses().get(0);
            log.info("Deployed process '{}' version {} (processDefinitionKey={})",
                    process.getBpmnProcessId(),
                    process.getVersion(),
                    process.getProcessDefinitionKey());

            return new DeployedWorkflowDefinition(
                    process.getBpmnProcessId(),
                    process.getProcessDefinitionKey(),
                    process.getVersion(),
                    process.getResourceName()
            );
        }

        // DMN-only resource: no BPMN process is deployed, the decisions are.
        Decision decision = event.getDecisions().get(0);
        log.info("Deployed decision '{}' version {} (decisionKey={})",
                decision.getDmnDecisionId(),
                decision.getVersion(),
                decision.getDecisionKey());

        return new DeployedWorkflowDefinition(
                decision.getDmnDecisionId(),
                decision.getDecisionKey(),
                decision.getVersion(),
                resourceName
        );
    }

    @Override
    public StartedWorkflowInstance startInstance(
            String bpmnProcessId,
            Map<String, Object> variables
    ) {
        ProcessInstanceEvent event = zeebeClient.newCreateInstanceCommand()
                .bpmnProcessId(bpmnProcessId)
                .latestVersion()
                .variables(variables)
                .send()
                .join();

        log.info("Started process instance '{}' (processInstanceKey={})",
                event.getBpmnProcessId(),
                event.getProcessInstanceKey());

        return new StartedWorkflowInstance(
                event.getBpmnProcessId(),
                event.getProcessInstanceKey(),
                event.getProcessDefinitionKey(),
                event.getVersion()
        );
    }

    @Override
    public List<EngineUserTask> findOpenUserTasks(long processInstanceKey) {
        SearchQueryResponse<UserTask> response = zeebeClient.newUserTaskQuery()
                .filter(f -> f.state("CREATED")
                        .processInstanceKey(processInstanceKey))
                .send()
                .join();

        return response.items().stream()
                .map(t -> new EngineUserTask(
                        t.getKey(),
                        t.getElementId(),
                        t.getBpmnProcessId(),
                        t.getProcessInstanceKey(),
                        t.getAssignee(),
                        t.getState(),
                        t.getCreationDate(),
                        t.getCompletionDate(),
                        t.getCandidateGroup()
                ))
                .toList();
    }

    @Override
    public List<EngineUserTask> findAllUserTasks(long processInstanceKey) {
        SearchQueryResponse<UserTask> response = zeebeClient.newUserTaskQuery()
                .filter(f -> f.processInstanceKey(processInstanceKey))
                .send()
                .join();

        return response.items().stream()
                .map(t -> new EngineUserTask(
                        t.getKey(),
                        t.getElementId(),
                        t.getBpmnProcessId(),
                        t.getProcessInstanceKey(),
                        t.getAssignee(),
                        t.getState(),
                        t.getCreationDate(),
                        t.getCompletionDate(),
                        t.getCandidateGroup()
                ))
                .toList();
    }

    @Override
    public void assignUserTask(long userTaskKey, String assignee) {
        zeebeClient.newUserTaskAssignCommand(userTaskKey)
                .assignee(assignee)
                .send()
                .join();
    }

    @Override
    public void completeUserTask(long userTaskKey, Map<String, Object> variables) {
        try {
            zeebeClient.newUserTaskCompleteCommand(userTaskKey)
                    .variables(variables)
                    .send()
                    .join();
        } catch (ClientException lostResponse) {
            if (isUserTaskStillOpen(userTaskKey)) {
                throw lostResponse;
            }
            log.warn("Engine completion for userTaskKey={} was applied despite {}: {}",
                    userTaskKey, lostResponse.getClass().getSimpleName(), lostResponse.getMessage());
        }
    }

    @Override
    public void setVariables(long processInstanceKey, Map<String, Object> variables) {
        zeebeClient.newSetVariablesCommand(processInstanceKey)
                .variables(variables)
                .send()
                .join();
        log.info("Set variables on process instance {}: {}", processInstanceKey, variables.keySet());
    }

    @Override
    public List<EngineIncident> getIncidents(long processInstanceKey) {
        SearchQueryResponse<Incident> response = zeebeClient.newIncidentQuery()
                .filter(f -> f.processInstanceKey(processInstanceKey))
                .send()
                .join();

        return response.items().stream()
                .map(i -> new EngineIncident(
                        i.getKey(),
                        i.getProcessInstanceKey(),
                        null,
                        i.getErrorMessage(),
                        i.getState()
                ))
                .toList();
    }

    @Override
    public void resolveIncident(long incidentKey) {
        zeebeClient.newResolveIncidentCommand(incidentKey)
                .send()
                .join();
        log.info("Resolved incident {}", incidentKey);
    }

    @Override
    public void cancelInstance(long processInstanceKey) {
        zeebeClient.newCancelInstanceCommand(processInstanceKey)
                .send()
                .join();
        log.info("Cancelled process instance {}", processInstanceKey);
    }

    @Override
    public Map<String, Object> getProcessInstanceVariables(long processInstanceKey) {
        try {
            java.net.http.HttpClient httpClient = java.net.http.HttpClient.newHttpClient();
            String indexPattern = "operate-variable-8.3.0_*";
            String query = "{\"query\":{\"bool\":{\"must\":[{\"term\":{\"processInstanceKey\":"
                    + processInstanceKey + "}}]}},\"size\":50}";
            java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder()
                    .uri(java.net.URI.create("http://camunda-elasticsearch:9200/"
                            + indexPattern + "/_search"))
                    .header("Content-Type", "application/json")
                    .header("Accept-Encoding", "identity")
                    .POST(java.net.http.HttpRequest.BodyPublishers.ofString(query))
                    .build();
            java.net.http.HttpResponse<String> httpClientResponse = httpClient.send(request,
                    java.net.http.HttpResponse.BodyHandlers.ofString());

            Map<String, Object> variables = new java.util.HashMap<>();
            if (httpClientResponse.statusCode() == 200 && httpClientResponse.body() != null) {
                var root = new com.fasterxml.jackson.databind.ObjectMapper()
                        .readTree(httpClientResponse.body());
                var hits = root.at("/hits/hits");
                if (hits.isArray()) {
                    for (var hit : hits) {
                        var src = hit.get("_source");
                        if (src != null) {
                            String name = src.get("name").asText();
                            String value = src.get("value").asText();
                            if (value.startsWith("\"") && value.endsWith("\"")) {
                                value = value.substring(1, value.length() - 1);
                            }
                            variables.put(name, value);
                        }
                    }
                }
            } else {
                log.warn("Failed to fetch variables for process instance {} (HTTP {})",
                        processInstanceKey, httpClientResponse.statusCode());
            }
            return variables;
        } catch (Exception e) {
            log.error("Error fetching variables for process instance {}", processInstanceKey, e);
            return java.util.Map.of();
        }
    }

    /**
     * True when the user task is still CREATED on the engine. Used to
     * disambiguate a completion whose response was lost (gateway/broker
     * timeout) from one that was actually rejected: a timed-out completion may
     * already have been applied by the broker.
     */
    private boolean isUserTaskStillOpen(long userTaskKey) {
        try {
            SearchQueryResponse<UserTask> response = zeebeClient.newUserTaskQuery()
                    .filter(f -> f.key(userTaskKey).state("CREATED"))
                    .send()
                    .join();
            return response.items().stream()
                    .anyMatch(t -> t.getKey() == userTaskKey);
        } catch (Exception verificationFailed) {
            log.warn("Could not verify engine state of userTaskKey={}: {}",
                    userTaskKey, verificationFailed.getMessage());
            return true;
        }
    }
}

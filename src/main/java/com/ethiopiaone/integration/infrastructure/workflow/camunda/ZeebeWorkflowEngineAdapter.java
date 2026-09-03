package com.ethiopiaone.integration.infrastructure.workflow.camunda;

import com.ethiopiaone.integration.application.port.out.WorkflowEngine;
import com.ethiopiaone.integration.application.service.workflow.DefinitionSyncProperties;
import com.ethiopiaone.integration.domain.model.DeployedWorkflowDefinition;
import com.ethiopiaone.integration.domain.model.EngineIncident;
import com.ethiopiaone.integration.domain.model.EngineProcessDefinition;
import com.ethiopiaone.integration.domain.model.EngineUserTask;
import com.ethiopiaone.integration.domain.model.StartedWorkflowInstance;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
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
    private final DefinitionSyncProperties definitionSyncProperties;

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final String COOKIE_HEADER = "Cookie";
    private static final String SESSION_COOKIE_NAME = "OPERATE-SESSION";

    private volatile String sessionCookie;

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

    @Override
    public List<EngineProcessDefinition> listDeployedProcessDefinitions() {
        List<EngineProcessDefinition> result = new ArrayList<>();
        try {
            ensureSession();
            String body = httpPost(definitionSyncProperties.getBaseUrl()
                    + "/v1/process-definitions/search",
                    "{\"size\":100,\"sort\":[{\"field\":\"version\",\"order\":\"DESC\"}]}");
            JsonNode root = OBJECT_MAPPER.readTree(body);
            JsonNode items = root.path("items");
            if (items.isArray()) {
                for (JsonNode item : items) {
                    String bpmnProcessId = item.path("bpmnProcessId").asText(null);
                    if (bpmnProcessId == null || bpmnProcessId.isBlank()) {
                        continue;
                    }
                    result.add(new EngineProcessDefinition(
                            bpmnProcessId,
                            item.path("key").asLong(),
                            item.path("version").asInt(),
                            item.path("resourceName").asText(null),
                            item.path("name").asText(null),
                            item.path("tenantId").asText(null),
                            item.path("hasStartForm").asBoolean(false)
                    ));
                }
            }
        } catch (Exception ex) {
            log.warn("Could not list deployed process definitions: {}", ex.getMessage());
        }
        return result;
    }

    @Override
    public byte[] getProcessDefinitionXml(long processDefinitionKey) {
        try {
            ensureSession();
            String xml = httpGet(definitionSyncProperties.getBaseUrl()
                    + "/v1/process-definitions/" + processDefinitionKey + "/xml");
            return xml.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception ex) {
            log.warn("Could not fetch process definition XML for key={}: {}",
                    processDefinitionKey, ex.getMessage());
            return new byte[0];
        }
    }

    /**
     * Authenticates against the Camunda REST API via its cookie login and
     * caches the session cookie. Returns silently when a session already
     * exists (the cached cookie is reused).
     */
    private void ensureSession() throws Exception {
        if (sessionCookie != null && !sessionCookie.isBlank()) {
            return;
        }
        String loginUrl = definitionSyncProperties.getBaseUrl()
                + "/api/login?username=" + definitionSyncProperties.getUsername()
                + "&password=" + definitionSyncProperties.getPassword();

        CookieManager cookieManager = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        HttpClient client = HttpClient.newBuilder()
                .cookieHandler(cookieManager)
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(loginUrl))
                .timeout(Duration.ofSeconds(20))
                .version(HttpClient.Version.HTTP_1_1)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 204 && response.statusCode() != 200) {
            throw new IllegalStateException("Camunda REST login failed (HTTP "
                    + response.statusCode() + ")");
        }
        sessionCookie = cookieManager.getCookieStore().getCookies().stream()
                .filter(c -> SESSION_COOKIE_NAME.equals(c.getName()))
                .map(c -> SESSION_COOKIE_NAME + "=" + c.getValue())
                .findFirst()
                .orElse(null);
        if (sessionCookie == null || sessionCookie.isBlank()) {
            throw new IllegalStateException("No session cookie received from Camunda REST login");
        }
        log.info("Established Camunda REST session for definition capture");
    }

    private String httpGet(String url) throws Exception {
        return send(url, "GET", null);
    }

    private String httpPost(String url, String jsonBody) throws Exception {
        return send(url, "POST", jsonBody);
    }

    private String send(String url, String method, String jsonBody) throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        HttpResponse<String> response =
                client.send(build(url, method, jsonBody), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 401) {
            // Session expired: re-authenticate and retry once.
            sessionCookie = null;
            response =
                    client.send(build(url, method, jsonBody), HttpResponse.BodyHandlers.ofString());
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Camunda REST " + url + " (HTTP "
                    + response.statusCode() + ")");
        }
        return response.body();
    }

    private HttpRequest build(String url, String method, String jsonBody) throws Exception {
        if (sessionCookie == null || sessionCookie.isBlank()) {
            ensureSession();
        }
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .version(HttpClient.Version.HTTP_1_1)
                .header(COOKIE_HEADER, sessionCookie);
        if ("POST".equals(method)) {
            builder.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody));
        } else {
            builder.GET();
        }
        return builder.build();
    }
}

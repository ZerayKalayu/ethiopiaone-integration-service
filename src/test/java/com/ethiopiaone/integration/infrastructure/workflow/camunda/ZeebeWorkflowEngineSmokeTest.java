package com.ethiopiaone.integration.infrastructure.workflow.camunda;

import com.ethiopiaone.integration.application.service.workflow.DefinitionSyncProperties;
import com.ethiopiaone.integration.domain.model.DeployedWorkflowDefinition;
import com.ethiopiaone.integration.domain.model.EngineUserTask;
import com.ethiopiaone.integration.domain.model.StartedWorkflowInstance;
import com.ethiopiaone.integration.infrastructure.config.workflow.SessionCookieCredentialsProvider;
import io.camunda.zeebe.client.ZeebeClient;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.core.io.ClassPathResource;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end smoke test against a live Zeebe engine.
 * <p>
 * Gated behind the JVM property {@code -Dcamunda.smoke=true} so plain {@code mvn test}
 * does not require a running engine. Run against a local engine with:
 * <pre>
 *   mvn test -Dtest=ZeebeWorkflowEngineSmokeTest -Dcamunda.smoke=true
 * </pre>
 */
@Tag("smoke")
@EnabledIfSystemProperty(named = "camunda.smoke", matches = "true")
class ZeebeWorkflowEngineSmokeTest {

    private static final String BPMN_RESOURCE = "passport-process-new.bpmn";
    private static final String BPMN_PROCESS_ID = "process-passport-application";

    @Test
    void deployStartAssignCompleteEndToEnd() throws Exception {
        String grpcAddress = System.getProperty("camunda.grpc.address", "http://localhost:26500");
        String restAddress = System.getProperty("camunda.rest.address", "http://localhost:8082");
        String username = System.getProperty("camunda.username", "demo");
        String password = System.getProperty("camunda.password", "demo");

        try (ZeebeClient client = ZeebeClient.newClientBuilder()
                .grpcAddress(URI.create(grpcAddress))
                .restAddress(URI.create(restAddress))
                .credentialsProvider(new SessionCookieCredentialsProvider(restAddress, username, password))
                // User-task queries have no gRPC implementation in Zeebe 8.6;
                // they route over the REST query API (CAMUNDA_REST_QUERY_ENABLED).
                .preferRestOverGrpc(true)
                .defaultRequestTimeout(Duration.ofSeconds(30))
                .usePlaintext()
                .build()) {

            DefinitionSyncProperties syncProperties = new DefinitionSyncProperties();
            syncProperties.setBaseUrl(restAddress);
            syncProperties.setUsername(username);
            syncProperties.setPassword(password);
            ZeebeWorkflowEngineAdapter engine =
                    new ZeebeWorkflowEngineAdapter(client, syncProperties);

            byte[] bpmn = new ClassPathResource(BPMN_RESOURCE).getInputStream().readAllBytes();
            DeployedWorkflowDefinition deployed = engine.deploy(bpmn, BPMN_RESOURCE);
            assertThat(deployed.bpmnProcessId()).isEqualTo(BPMN_PROCESS_ID);

            StartedWorkflowInstance instance = engine.startInstance(
                    BPMN_PROCESS_ID,
                    Map.of("citizenName", "Smoke Test Citizen"));
            assertThat(instance.processInstanceKey()).isPositive();

            // The passport process runs through three sequential user tasks:
            // Activity_1ackfqe (Receive) -> Activity_1272mt7 (Review) -> Activity_0l9am06 (Approve).
            completeTask(engine, instance, "Activity_1ackfqe", Map.of());
            completeTask(engine, instance, "Activity_1272mt7", Map.of("docValid", true));
            completeTask(engine, instance, "Activity_0l9am06", Map.of("approved", true));

            awaitNoOpenTasks(engine, instance.processInstanceKey(), Duration.ofSeconds(30));
        }
    }

    private void completeTask(
            ZeebeWorkflowEngineAdapter engine,
            StartedWorkflowInstance instance,
            String elementId,
            Map<String, Object> variables) throws InterruptedException {
        EngineUserTask task = awaitTask(engine, instance, elementId, Duration.ofSeconds(30));
        engine.assignUserTask(task.key(), "demo");
        engine.completeUserTask(task.key(), variables);
    }

    private EngineUserTask awaitTask(
            ZeebeWorkflowEngineAdapter engine,
            StartedWorkflowInstance instance,
            String elementId,
            Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            // The REST user-task query reads Operate's imported view, which lags
            // the broker by a few seconds behind the running process.
            List<EngineUserTask> openTasks = engine.findOpenUserTasks(instance.processInstanceKey());
            for (EngineUserTask task : openTasks) {
                if (elementId.equals(task.elementId())) {
                    return task;
                }
            }
            Thread.sleep(2000);
        }
        List<EngineUserTask> openTasks = engine.findOpenUserTasks(instance.processInstanceKey());
        throw new AssertionError("Expected open task " + elementId + " but found: " + openTasks);
    }

    private List<EngineUserTask> awaitOpenTasks(
            ZeebeWorkflowEngineAdapter engine,
            long processInstanceKey,
            Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        List<EngineUserTask> openTasks = List.of();
        while (System.nanoTime() < deadline) {
            // The REST user-task query reads Operate's imported view, which lags
            // the broker by a few seconds after instance start.
            openTasks = engine.findOpenUserTasks(processInstanceKey);
            if (!openTasks.isEmpty()) {
                return openTasks;
            }
            Thread.sleep(2000);
        }
        return openTasks;
    }

    private void awaitNoOpenTasks(
            ZeebeWorkflowEngineAdapter engine,
            long processInstanceKey,
            Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (engine.findOpenUserTasks(processInstanceKey).isEmpty()) {
                return;
            }
            Thread.sleep(2000);
        }
        assertThat(engine.findOpenUserTasks(processInstanceKey)).isEmpty();
    }
}

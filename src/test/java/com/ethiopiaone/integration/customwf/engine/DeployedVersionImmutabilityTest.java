package com.ethiopiaone.integration.customwf.engine;

import com.ethiopiaone.integration.customwf.application.service.CustomWorkflowEngineService;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDefinition;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstance;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfTask;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.BpmnDiagramLayoutEngine;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.BpmnXmlParser;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.CustomWfModelParserAdapter;
import com.ethiopiaone.integration.infrastructure.email.TaskNotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * A deployed custom-engine definition version is immutable, and a running
 * instance keeps the definition it started with.
 *
 * <p>Reproduces the defect where the modeler's "Save draft"
 * ({@code PUT /definitions/{id}} -&gt; {@code CustomWorkflowEngineService#saveDraft})
 * re-saved the {@code custom_wf_definition} row in place — same id, same
 * version, new {@code bpmn_xml}. Because the production adapter returns
 * {@code model == null} on read, {@code getModel(instance.definitionId())} re-parses
 * that stored XML on every engine step, so an already-running instance silently
 * switched to the edited model mid-flight.</p>
 */
class DeployedVersionImmutabilityTest {

    private static final String KEY = "immutable-version-process";

    /** v1 as deployed: one human task, then straight to the end. */
    private static final String ORIGINAL_XML = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                              xmlns:zeebe="http://camunda.org/schema/zeebe/1.0"
                              id="Definitions_1" targetNamespace="http://bpmn.io/schema/bpmn">
              <bpmn:process id="immutable-version-process" isExecutable="true">
                <bpmn:startEvent id="StartEvent_1">
                  <bpmn:outgoing>Flow_1</bpmn:outgoing>
                </bpmn:startEvent>
                <bpmn:sequenceFlow id="Flow_1" sourceRef="StartEvent_1" targetRef="UserTask_Review" />
                <bpmn:userTask id="UserTask_Review" name="Review">
                  <bpmn:extensionElements>
                    <zeebe:userTask />
                  </bpmn:extensionElements>
                  <bpmn:incoming>Flow_1</bpmn:incoming>
                  <bpmn:outgoing>Flow_2</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:sequenceFlow id="Flow_2" sourceRef="UserTask_Review" targetRef="EndEvent_1" />
                <bpmn:endEvent id="EndEvent_1">
                  <bpmn:incoming>Flow_2</bpmn:incoming>
                </bpmn:endEvent>
              </bpmn:process>
            </bpmn:definitions>
            """;

    /** The modeler's edited canvas: an extra review step inserted after the task. */
    private static final String EDITED_XML = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                              xmlns:zeebe="http://camunda.org/schema/zeebe/1.0"
                              id="Definitions_1" targetNamespace="http://bpmn.io/schema/bpmn">
              <bpmn:process id="immutable-version-process" isExecutable="true">
                <bpmn:startEvent id="StartEvent_1">
                  <bpmn:outgoing>Flow_1</bpmn:outgoing>
                </bpmn:startEvent>
                <bpmn:sequenceFlow id="Flow_1" sourceRef="StartEvent_1" targetRef="UserTask_Review" />
                <bpmn:userTask id="UserTask_Review" name="Review">
                  <bpmn:extensionElements>
                    <zeebe:userTask />
                  </bpmn:extensionElements>
                  <bpmn:incoming>Flow_1</bpmn:incoming>
                  <bpmn:outgoing>Flow_2</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:sequenceFlow id="Flow_2" sourceRef="UserTask_Review" targetRef="UserTask_Escalate" />
                <bpmn:userTask id="UserTask_Escalate" name="Escalate">
                  <bpmn:extensionElements>
                    <zeebe:userTask />
                  </bpmn:extensionElements>
                  <bpmn:incoming>Flow_2</bpmn:incoming>
                  <bpmn:outgoing>Flow_3</bpmn:outgoing>
                </bpmn:userTask>
                <bpmn:sequenceFlow id="Flow_3" sourceRef="UserTask_Escalate" targetRef="EndEvent_1" />
                <bpmn:endEvent id="EndEvent_1">
                  <bpmn:incoming>Flow_3</bpmn:incoming>
                </bpmn:endEvent>
              </bpmn:process>
            </bpmn:definitions>
            """;

    private InMemoryCustomWfPorts.Definitions definitions;
    private InMemoryCustomWfPorts.Instances instances;
    private InMemoryCustomWfPorts.Tokens tokens;
    private InMemoryCustomWfPorts.Tasks tasks;
    private InMemoryCustomWfPorts.Drafts drafts;
    private CustomWorkflowEngineService engine;

    @BeforeEach
    void setUp() {
        definitions = InMemoryCustomWfPorts.definitions();
        instances = InMemoryCustomWfPorts.instances();
        tokens = InMemoryCustomWfPorts.tokens();
        tasks = InMemoryCustomWfPorts.tasks();
        drafts = InMemoryCustomWfPorts.drafts();
        BpmnXmlParser parser = new BpmnXmlParser();
        engine = new CustomWorkflowEngineService(
                definitions, instances, tokens, tasks,
                (instanceKey, elementId, topic, variables, headers) -> Map.of(),
                new InMemoryCustomWfPorts.SilentNotifier(),
                new CustomWfModelParserAdapter(parser),
                InMemoryCustomWfPorts.transitions(),
                new BpmnDiagramLayoutEngine(parser),
                mock(TaskNotificationService.class),
                drafts);
    }

    @Test
    @DisplayName("A running instance keeps the definition version it started with after a draft save")
    void runningInstanceKeepsTheDefinitionItStartedWith() {
        CustomWfDefinition v1 = engine.deploy(KEY, "v1", ORIGINAL_XML);
        CustomWfInstance instance = engine.startInstance(v1.id(), "APP-1", Map.of(), null);

        assertThat(instance.status()).isEqualTo(CustomWfInstanceStatus.ACTIVE);
        List<CustomWfTask> before = tasks.findByInstanceKey(instance.id());
        assertThat(before).hasSize(1);
        assertThat(before.get(0).elementId()).isEqualTo("UserTask_Review");

        // The modeler saves its edited canvas. This must not touch v1.
        engine.saveDraft(v1.id(), "v1 edited", EDITED_XML);

        engine.completeTask(before.get(0).id());

        CustomWfInstance after = instances.findById(instance.id()).orElseThrow();
        assertThat(after.status())
                .as("instance must run the model it started with, not the edited draft")
                .isEqualTo(CustomWfInstanceStatus.COMPLETED);
        assertThat(tokens.elementTrace(instance.id()))
                .as("token trace must follow the v1 model (no UserTask_Escalate)")
                .containsExactly("StartEvent_1", "UserTask_Review", "EndEvent_1");
        assertThat(tasks.findByInstanceKey(instance.id()))
                .as("v1 has exactly one user task; the edited draft adds a second")
                .hasSize(1);
    }

    @Test
    @DisplayName("Saving a draft never mutates a deployed custom_wf_definition row")
    void savingADraftNeverMutatesADeployedDefinitionRow() {
        CustomWfDefinition v1 = engine.deploy(KEY, "v1", ORIGINAL_XML);
        String storedAtDeploy = definitions.findById(v1.id()).orElseThrow().bpmnXml();

        engine.saveDraft(v1.id(), "v1 edited", EDITED_XML);

        CustomWfDefinition after = definitions.findById(v1.id()).orElseThrow();
        assertThat(after.version()).isEqualTo(1);
        assertThat(after.name()).isEqualTo("v1");
        assertThat(after.bpmnXml())
                .as("custom_wf_definition.bpmn_xml is append-only")
                .isEqualTo(storedAtDeploy);

        assertThat(definitions.findByDefinitionKey(KEY))
                .as("a draft save must not create a definition version either")
                .hasSize(1);
    }

    @Test
    @DisplayName("The edited canvas is retained as a draft, ready to be deployed as a new version")
    void editedCanvasIsRetainedAsADraft() {
        CustomWfDefinition v1 = engine.deploy(KEY, "v1", ORIGINAL_XML);

        engine.saveDraft(v1.id(), "v1 edited", EDITED_XML);

        assertThat(drafts.findAll()).hasSize(1);
        String draftXml = drafts.findAll().get(0).bpmnXml();
        assertThat(draftXml).contains("UserTask_Escalate");

        CustomWfDefinition v2 = engine.deploy(KEY, "v2", draftXml);
        assertThat(v2.id()).isNotEqualTo(v1.id());
        assertThat(v2.version()).isEqualTo(2);
        assertThat(definitions.findByDefinitionKey(KEY)).hasSize(2);
    }

    @Test
    @DisplayName("An instance started on v1 keeps running v1 after v2 is deployed")
    void instanceStartedOnV1KeepsRunningV1AfterV2IsDeployed() {
        CustomWfDefinition v1 = engine.deploy(KEY, "v1", ORIGINAL_XML);
        CustomWfInstance instance = engine.startInstance(v1.id(), "APP-1", Map.of(), null);
        List<CustomWfTask> before = tasks.findByInstanceKey(instance.id());
        assertThat(before).hasSize(1);

        engine.deploy(KEY, "v2", EDITED_XML);

        engine.completeTask(before.get(0).id());

        CustomWfInstance after = instances.findById(instance.id()).orElseThrow();
        assertThat(after.definitionVersion()).isEqualTo(1);
        assertThat(after.status()).isEqualTo(CustomWfInstanceStatus.COMPLETED);
        assertThat(tokens.elementTrace(instance.id()))
                .containsExactly("StartEvent_1", "UserTask_Review", "EndEvent_1");
    }

    @Test
    @DisplayName("Deploy always appends a new immutable version")
    void deployAlwaysAppendsANewVersion() {
        CustomWfDefinition v1 = engine.deploy(KEY, "v1", ORIGINAL_XML);
        CustomWfDefinition v2 = engine.deploy(KEY, "v2", EDITED_XML);

        assertThat(v2.id()).isNotEqualTo(v1.id());
        assertThat(v2.version()).isEqualTo(2);
        assertThat(definitions.findByDefinitionKey(KEY)).hasSize(2);
        assertThat(definitions.findById(v1.id()).orElseThrow().bpmnXml()).doesNotContain("UserTask_Escalate");
    }
}

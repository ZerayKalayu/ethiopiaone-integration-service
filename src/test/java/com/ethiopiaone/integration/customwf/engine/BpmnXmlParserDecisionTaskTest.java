package com.ethiopiaone.integration.customwf.engine;

import com.ethiopiaone.integration.customwf.domain.enums.CustomWfElementType;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfProcessModel;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.BpmnXmlParser;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BpmnXmlParserDecisionTaskTest {

    private static final String BPMN = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                              xmlns:zeebe="http://camunda.org/schema/zeebe/1.0"
                              xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                              id="defs" targetNamespace="http://bpmn.io/schema/bpmn">
              <bpmn:process id="test-decision" name="Test Decision" isExecutable="true">
                <bpmn:startEvent id="StartEvent_1">
                  <bpmn:outgoing>Flow_1</bpmn:outgoing>
                </bpmn:startEvent>
                <bpmn:businessRuleTask id="BusinessRuleTask_Eligibility" name="Check Eligibility">
                  <bpmn:extensionElements>
                    <zeebe:calledDecision decisionId="businessEligibility" resultVariable="decision" />
                  </bpmn:extensionElements>
                  <bpmn:incoming>Flow_1</bpmn:incoming>
                  <bpmn:outgoing>Flow_2</bpmn:outgoing>
                </bpmn:businessRuleTask>
                <bpmn:serviceTask id="RuleTask_ByTopic" name="Decision By Topic">
                  <bpmn:extensionElements>
                    <zeebe:taskDefinition type="decision-eval" />
                    <zeebe:taskHeaders>
                      <zeebe:header key="decisionId" value="businessEligibility" />
                    </zeebe:taskHeaders>
                  </bpmn:extensionElements>
                  <bpmn:incoming>Flow_2</bpmn:incoming>
                  <bpmn:outgoing>Flow_3</bpmn:outgoing>
                </bpmn:serviceTask>
                <bpmn:sendTask id="SendTask_1" name="Notify">
                  <bpmn:extensionElements>
                    <zeebe:taskDefinition type="send-email" />
                    <zeebe:taskHeaders>
                      <zeebe:header key="emailType" value="application-approved" />
                    </zeebe:taskHeaders>
                  </bpmn:extensionElements>
                  <bpmn:incoming>Flow_3</bpmn:incoming>
                  <bpmn:outgoing>Flow_4</bpmn:outgoing>
                </bpmn:sendTask>
                <bpmn:endEvent id="EndEvent_1">
                  <bpmn:incoming>Flow_4</bpmn:incoming>
                </bpmn:endEvent>
                <bpmn:sequenceFlow id="Flow_1" sourceRef="StartEvent_1" targetRef="BusinessRuleTask_Eligibility" />
                <bpmn:sequenceFlow id="Flow_2" sourceRef="BusinessRuleTask_Eligibility" targetRef="RuleTask_ByTopic" />
                <bpmn:sequenceFlow id="Flow_3" sourceRef="RuleTask_ByTopic" targetRef="SendTask_1" />
                <bpmn:sequenceFlow id="Flow_4" sourceRef="SendTask_1" targetRef="EndEvent_1" />
              </bpmn:process>
            </bpmn:definitions>
            """;

    private final BpmnXmlParser parser = new BpmnXmlParser();

    @Test
    void mapsBusinessRuleTaskToServiceTaskWithDecisionHeaders() {
        CustomWfProcessModel model = parser.parse("test-decision", BPMN);

        var node = model.node("BusinessRuleTask_Eligibility").orElseThrow();
        assertThat(node.type()).isEqualTo(CustomWfElementType.SERVICE_TASK);
        assertThat(node.taskTopic()).isEqualTo("decision-eval");
        assertThat(node.customHeaders())
                .containsEntry("decisionId", "businessEligibility")
                .containsEntry("resultVariable", "decision");
        assertThat(node.outgoingFlowIds()).containsExactly("Flow_2");
    }

    @Test
    void readsServiceTaskStyleDecisionNode() {
        CustomWfProcessModel model = parser.parse("test-decision", BPMN);

        var node = model.node("RuleTask_ByTopic").orElseThrow();
        assertThat(node.type()).isEqualTo(CustomWfElementType.SERVICE_TASK);
        assertThat(node.taskTopic()).isEqualTo("decision-eval");
        assertThat(node.customHeaders()).containsEntry("decisionId", "businessEligibility");
    }

    @Test
    void mapsSendTaskToServiceTaskKeepingTopicAndHeaders() {
        CustomWfProcessModel model = parser.parse("test-decision", BPMN);

        var node = model.node("SendTask_1").orElseThrow();
        assertThat(node.type()).isEqualTo(CustomWfElementType.SERVICE_TASK);
        assertThat(node.taskTopic()).isEqualTo("send-email");
        assertThat(node.customHeaders()).containsEntry("emailType", "application-approved");
    }

    @Test
    void keepsFullSequenceFlowGraph() {
        CustomWfProcessModel model = parser.parse("test-decision", BPMN);

        assertThat(model.flows()).hasSize(4);
        assertThat(model.startElementId()).isEqualTo("StartEvent_1");
    }
}

package com.ethiopiaone.integration.customwf.engine;

import com.ethiopiaone.integration.customwf.domain.model.CustomWfProcessModel;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.BpmnXmlParser;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BpmnXmlParserHeadersTest {

    private static final String BPMN = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                              xmlns:zeebe="http://camunda.org/schema/zeebe/1.0"
                              xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                              id="defs" targetNamespace="http://bpmn.io/schema/bpmn">
              <bpmn:process id="test-email" name="Test Email" isExecutable="true">
                <bpmn:startEvent id="StartEvent_1">
                  <bpmn:outgoing>Flow_1</bpmn:outgoing>
                </bpmn:startEvent>
                <bpmn:serviceTask id="Email_1received" name="Send Application Received Email">
                  <bpmn:extensionElements>
                    <zeebe:taskDefinition type="send-email" />
                    <zeebe:taskHeaders>
                      <zeebe:header key="emailType" value="application-received" />
                    </zeebe:taskHeaders>
                  </bpmn:extensionElements>
                  <bpmn:incoming>Flow_1</bpmn:incoming>
                  <bpmn:outgoing>Flow_2</bpmn:outgoing>
                </bpmn:serviceTask>
                <bpmn:serviceTask id="Email_plain" name="Send Plain Email">
                  <bpmn:extensionElements>
                    <zeebe:taskDefinition type="send-email" />
                  </bpmn:extensionElements>
                  <bpmn:incoming>Flow_2</bpmn:incoming>
                  <bpmn:outgoing>Flow_3</bpmn:outgoing>
                </bpmn:serviceTask>
                <bpmn:endEvent id="EndEvent_1">
                  <bpmn:incoming>Flow_3</bpmn:incoming>
                </bpmn:endEvent>
                <bpmn:sequenceFlow id="Flow_1" sourceRef="StartEvent_1" targetRef="Email_1received" />
                <bpmn:sequenceFlow id="Flow_2" sourceRef="Email_1received" targetRef="Email_plain" />
                <bpmn:sequenceFlow id="Flow_3" sourceRef="Email_plain" targetRef="EndEvent_1" />
              </bpmn:process>
            </bpmn:definitions>
            """;

    private final BpmnXmlParser parser = new BpmnXmlParser();

    @Test
    void parsesTopicAndEmailTypeHeaderFromServiceTask() {
        CustomWfProcessModel model = parser.parse("test-email", BPMN);

        var node = model.node("Email_1received").orElseThrow();
        assertThat(node.taskTopic()).isEqualTo("send-email");
        assertThat(node.customHeaders()).containsEntry("emailType", "application-received");
    }

    @Test
    void returnsEmptyHeadersWhenNotDeclared() {
        CustomWfProcessModel model = parser.parse("test-email", BPMN);

        var node = model.node("Email_plain").orElseThrow();
        assertThat(node.taskTopic()).isEqualTo("send-email");
        assertThat(node.customHeaders()).isEmpty();
    }

    /**
     * The modeler's moddle nests {@code taskHeaders} INSIDE {@code taskDefinition}
     * (TaskDefinition.taskHeaders), unlike the Zeebe sibling shape above. The parser
     * must read the header from either placement, or a modeler-authored email task
     * loses its {@code emailType} and silently sends nothing.
     */
    private static final String NESTED_BPMN = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                              xmlns:ethio="https://ethiopiaone.io/schema/1.0/bpmn"
                              xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                              id="defs" targetNamespace="http://bpmn.io/schema/bpmn">
              <bpmn:process id="test-email" name="Test Email" isExecutable="true">
                <bpmn:startEvent id="StartEvent_1">
                  <bpmn:outgoing>Flow_1</bpmn:outgoing>
                </bpmn:startEvent>
                <bpmn:serviceTask id="Email_nested" name="Send Document Rejection Email">
                  <bpmn:extensionElements>
                    <ethio:taskDefinition type="send-email">
                      <ethio:taskHeaders>
                        <ethio:header key="emailType" value="application-docs-rejected" />
                      </ethio:taskHeaders>
                    </ethio:taskDefinition>
                  </bpmn:extensionElements>
                  <bpmn:incoming>Flow_1</bpmn:incoming>
                  <bpmn:outgoing>Flow_2</bpmn:outgoing>
                </bpmn:serviceTask>
                <bpmn:endEvent id="EndEvent_1">
                  <bpmn:incoming>Flow_2</bpmn:incoming>
                </bpmn:endEvent>
                <bpmn:sequenceFlow id="Flow_1" sourceRef="StartEvent_1" targetRef="Email_nested" />
                <bpmn:sequenceFlow id="Flow_2" sourceRef="Email_nested" targetRef="EndEvent_1" />
              </bpmn:process>
            </bpmn:definitions>
            """;

    @Test
    void parsesEmailTypeHeaderFromModelerNestedTaskDefinition() {
        CustomWfProcessModel model = parser.parse("test-email", NESTED_BPMN);

        var node = model.node("Email_nested").orElseThrow();
        assertThat(node.taskTopic()).isEqualTo("send-email");
        assertThat(node.customHeaders()).containsEntry("emailType", "application-docs-rejected");
    }
}
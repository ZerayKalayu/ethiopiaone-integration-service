package com.ethiopiaone.integration.customwf.application.service;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDefinitionRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDraftRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfEventNotifier;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceTransitionRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfModelParser;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfServiceTaskDispatcher;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfTaskRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfTokenRepository;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfFlowNode;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfProcessModel;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfSequenceFlow;
import com.ethiopiaone.integration.infrastructure.email.TaskNotificationService;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class CustomWorkflowEngineServiceGatewayTest {

    private CustomWorkflowEngineService service() {
        return new CustomWorkflowEngineService(
                mock(CustomWfDefinitionRepository.class),
                mock(CustomWfInstanceRepository.class),
                mock(CustomWfTokenRepository.class),
                mock(CustomWfTaskRepository.class),
                mock(CustomWfServiceTaskDispatcher.class),
                mock(CustomWfEventNotifier.class),
                mock(CustomWfModelParser.class),
                mock(CustomWfInstanceTransitionRepository.class),
                mock(com.ethiopiaone.integration.customwf.infrastructure.engine.parser.BpmnDiagramLayoutEngine.class),
                mock(TaskNotificationService.class),
                mock(CustomWfDraftRepository.class));
    }

    private CustomWfFlowNode gateway(String id, String... flowIds) {
        return new CustomWfFlowNode(id, "Decide", com.ethiopiaone.integration.customwf.domain.enums.CustomWfElementType.EXCLUSIVE_GATEWAY,
                null, null, null, null, List.of(), List.of(flowIds), Map.of(), null);
    }

    private CustomWfProcessModel model(CustomWfFlowNode gateway, CustomWfSequenceFlow... flows) {
        return new CustomWfProcessModel("def-key", "proc", "Proc",
                List.of(gateway), List.of(flows), gateway.id());
    }

    private Object invokeChoose(CustomWorkflowEngineService s, CustomWfFlowNode gw,
                                Map<String, Object> vars, CustomWfProcessModel model) throws Throwable {
        Method m = CustomWorkflowEngineService.class.getDeclaredMethod(
                "chooseOutgoingFlow", CustomWfFlowNode.class, Map.class, CustomWfProcessModel.class);
        m.setAccessible(true);
        try {
            return m.invoke(s, gw, vars, model);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    @Test
    void missingGatewayConditionVariableNamesVariableGatewayAndFlow() throws Exception {
        CustomWfFlowNode gw = gateway("Gateway_1", "flowAccept", "flowReject");
        CustomWfSequenceFlow accept = new CustomWfSequenceFlow("flowAccept", "Gateway_1", "Task_A",
                "docValid = true", false);
        CustomWfSequenceFlow reject = new CustomWfSequenceFlow("flowReject", "Gateway_1", "Task_B",
                "docValid = false", false);
        CustomWfProcessModel model = model(gw, accept, reject);

        // docValid is referenced by both conditions but absent from variables.
        assertThatThrownBy(() -> invokeChoose(service(), gw, Map.of(), model))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("docValid")
                .hasMessageContaining("Gateway_1")
                .hasMessageContaining("flowAccept");
    }

    @Test
    void missingBareGatewayVariableNamesVariableGatewayAndFlow() throws Exception {
        CustomWfFlowNode gw = gateway("Gateway_2", "flowX");
        CustomWfSequenceFlow flowX = new CustomWfSequenceFlow("flowX", "Gateway_2", "Task_Y",
                "approved", false);
        CustomWfProcessModel model = model(gw, flowX);

        // A bare variable reference that is not set.
        assertThatThrownBy(() -> invokeChoose(service(), gw, Map.of(), model))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("approved")
                .hasMessageContaining("Gateway_2")
                .hasMessageContaining("flowX");
    }

    @Test
    void defaultFlowTakenWhenNoConditionMatches() throws Exception {
        CustomWfFlowNode gw = gateway("Gateway_3", "flowCond", "flowDefault");
        CustomWfSequenceFlow cond = new CustomWfSequenceFlow("flowCond", "Gateway_3", "Task_A",
                "docValid = true", false);
        CustomWfSequenceFlow def = new CustomWfSequenceFlow("flowDefault", "Gateway_3", "Task_B",
                null, true);
        CustomWfProcessModel model = model(gw, cond, def);

        Object chosen = invokeChoose(service(), gw, Map.of("docValid", false), model);
        assertThat(chosen).isEqualTo("flowDefault");
    }
}

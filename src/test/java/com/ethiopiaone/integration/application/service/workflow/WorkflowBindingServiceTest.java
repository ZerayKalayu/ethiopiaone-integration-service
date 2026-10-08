package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.PublicServiceRepository;
import com.ethiopiaone.integration.application.port.out.ServiceWorkflowBindingRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowDefinitionRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowEngine;
import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A13: {@code seedFromConfig} is a read-only presence check. It must never
 * insert a synthetic binding, must not fail startup when a configured process
 * has no row, and must not touch rows that already exist.
 */
class WorkflowBindingServiceTest {

    private ServiceWorkflowBindingRepository bindings;
    private WorkflowProperties props;

    @BeforeEach
    void setUp() {
        bindings = mock(ServiceWorkflowBindingRepository.class);
        props = new WorkflowProperties();
    }

    private WorkflowBindingService service() {
        return new WorkflowBindingService(
                bindings,
                mock(WorkflowDefinitionRepository.class),
                mock(WorkflowEngine.class),
                props,
                mock(ProcessDefinitionMetadataService.class),
                mock(PublicServiceRepository.class));
    }

    private static WorkflowProperties.ProcessDefinition processDefinition(
            UUID serviceId, String serviceCategory, String bpmnProcessId) {
        WorkflowProperties.ProcessDefinition def = new WorkflowProperties.ProcessDefinition();
        def.setServiceId(serviceId);
        def.setServiceCategory(serviceCategory);
        def.setBpmnProcessId(bpmnProcessId);
        return def;
    }

    @Test
    void seedFromConfigDoesNotInsertWhenNoBindingExistsForTheCategory() {
        props.setProcessDefinitions(List.of(
                processDefinition(null, "Business", "BusinessRegistration")));

        assertThatCode(() -> service().seedFromConfig()).doesNotThrowAnyException();

        verify(bindings).findByServiceCategory("Business");
        verify(bindings, never()).save(any(ServiceWorkflowBinding.class));
    }

    @Test
    void seedFromConfigDoesNotInventAServiceIdForACategoryOnlyEntry() {
        props.setProcessDefinitions(List.of(
                processDefinition(null, "Business", "BusinessRegistration")));

        service().seedFromConfig();

        verify(bindings, never()).findByServiceId(any(UUID.class));
        verify(bindings, never()).save(any(ServiceWorkflowBinding.class));
    }

    @Test
    void seedFromConfigDoesNotRewriteAnExistingBinding() {
        UUID serviceId = UUID.randomUUID();
        when(bindings.findByServiceId(serviceId)).thenReturn(Optional.of(
                ServiceWorkflowBinding.builder()
                        .id(UUID.randomUUID())
                        .serviceId(serviceId)
                        .packageId(7L)
                        .serviceType("NEW")
                        .lifecycleStatus("ACTIVE")
                        .active(true)
                        .build()));

        props.setProcessDefinitions(List.of(
                processDefinition(serviceId, "Business", "BusinessRegistration")));

        service().seedFromConfig();

        verify(bindings, never()).save(any(ServiceWorkflowBinding.class));
    }

    @Test
    void seedFromConfigKeepsCheckingAfterAMissingBinding() {
        props.setProcessDefinitions(List.of(
                processDefinition(null, "Business", "BusinessRegistration"),
                processDefinition(null, "Trade", "TradeLicense")));

        assertThatCode(() -> service().seedFromConfig()).doesNotThrowAnyException();

        verify(bindings).findByServiceCategory("Business");
        verify(bindings).findByServiceCategory("Trade");
        verify(bindings, never()).save(any(ServiceWorkflowBinding.class));
    }
}

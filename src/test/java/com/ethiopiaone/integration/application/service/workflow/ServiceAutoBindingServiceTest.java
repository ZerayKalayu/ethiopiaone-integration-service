package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.PublicServiceRepository;
import com.ethiopiaone.integration.application.port.out.ServiceWorkflowBindingRepository;
import com.ethiopiaone.integration.domain.model.PublicService;
import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Auto-bind must never insert a {@code service_workflow_binding} row with a
 * synthetic service id - the same rule A13 applies to
 * {@code seedFromConfig}. A binding is only created from the id of a real
 * {@code public_service} that matches the {@code bpmnProcessId}; when no such
 * row exists, the attempt is logged as a WARN and skipped, never saved.
 */
class ServiceAutoBindingServiceTest {

    private ServiceWorkflowBindingRepository bindings;
    private PublicServiceRepository services;

    private ServiceAutoBindingService service() {
        return new ServiceAutoBindingService(bindings, services, new DefinitionSyncProperties());
    }

    @BeforeEach
    void setUp() {
        bindings = mock(ServiceWorkflowBindingRepository.class);
        services = mock(PublicServiceRepository.class);
    }

    @Test
    void autoBindSkipsWithoutInsertingWhenNoPublicServiceMatchesTheProcess() {
        when(services.findByBpmnProcessId("process-business-new")).thenReturn(Optional.empty());

        assertThatCode(() -> service().autoBind("process-business-new", 2001L))
                .doesNotThrowAnyException();

        verify(bindings, never()).save(any(ServiceWorkflowBinding.class));
    }

    @Test
    void autoBindUsesTheRealPublicServiceIdAndNeverASyntheticOne() {
        UUID realServiceId = UUID.fromString("aaaaaaa1-0000-0000-0000-000000000004");
        when(services.findByBpmnProcessId("process-business-new")).thenReturn(Optional.of(
                PublicService.builder()
                        .id(realServiceId)
                        .name("Business License")
                        .build()));
        UUID synthetic = UUID.nameUUIDFromBytes(
                ("service-category:Business").getBytes(StandardCharsets.UTF_8));

        service().autoBind("process-business-new", 2001L);

        ArgumentCaptor<ServiceWorkflowBinding> captor = ArgumentCaptor.forClass(ServiceWorkflowBinding.class);
        verify(bindings).save(captor.capture());
        assertThat(captor.getValue().getServiceId()).isEqualTo(realServiceId);
        assertThat(captor.getValue().getServiceId()).isNotEqualTo(synthetic);
    }

    @Test
    void autoBindDoesNotLookUpOrSaveWhenABindingAlreadyExistsForTheCategory() {
        when(bindings.findByServiceCategory("Business")).thenReturn(Optional.of(
                ServiceWorkflowBinding.builder()
                        .serviceId(UUID.randomUUID())
                        .build()));

        service().autoBind("process-business-new", 2001L);

        verify(services, never()).findByBpmnProcessId(any());
        verify(bindings, never()).save(any(ServiceWorkflowBinding.class));
    }
}
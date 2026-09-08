package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.ServiceWorkflowBindingRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowDefinitionRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowEngine;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.DeployedWorkflowDefinition;
import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;
import com.ethiopiaone.integration.domain.model.WorkflowDefinition;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Resolves the Camunda BPMN process that handles a citizen service and keeps
 * the {@code service_workflow_binding} table in sync with config and deployed
 * definitions. One service -> one process.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowBindingService {

    private final ServiceWorkflowBindingRepository bindingRepository;
    private final WorkflowDefinitionRepository definitionRepository;
    private final WorkflowEngine workflowEngine;
    private final WorkflowProperties workflowProperties;
    private final ProcessDefinitionMetadataService processDefinitionMetadataService;

    /**
     * Upserts a binding for every configured process definition. A configured
     * {@code serviceId} takes precedence; otherwise the binding is keyed by the
     * service category with a stable synthetic service id so the column stays
     * non-null and lookup by category keeps working.
     */
    public void seedFromConfig() {
        for (WorkflowProperties.ProcessDefinition configured : workflowProperties.getProcessDefinitions()) {
            Optional<ServiceWorkflowBinding> existing =
                    configured.getServiceId() != null
                            ? bindingRepository.findByServiceId(configured.getServiceId())
                            : bindingRepository.findByServiceCategory(configured.getServiceCategory());

            ServiceWorkflowBinding binding = existing.orElseGet(() -> ServiceWorkflowBinding.builder()
                    .serviceId(configured.getServiceId() != null
                            ? configured.getServiceId()
                            : stableServiceId(configured.getServiceCategory()))
                    .serviceCategory(configured.getServiceCategory())
                    .serviceName(configured.getServiceCategory())
                    .build());

            bindingRepository.save(ServiceWorkflowBinding.builder()
                    .id(binding.getId())
                    .serviceId(binding.getServiceId())
                    .serviceCategory(configured.getServiceCategory() != null
                            ? configured.getServiceCategory()
                            : binding.getServiceCategory())
                    .serviceName(configured.getServiceCategory() != null
                            ? configured.getServiceCategory()
                            : binding.getServiceName())
                    .bpmnProcessId(configured.getBpmnProcessId())
                    .processDefinitionKey(binding.getProcessDefinitionKey())
                    .active(true)
                    .lifecycleStatus(binding.getLifecycleStatus() != null
                            ? binding.getLifecycleStatus() : "ACTIVE")
                    .createdAt(binding.getCreatedAt())
                    .updatedAt(LocalDateTime.now())
                    .build());
        }
    }

    /**
     * Resolves the latest deployed definition for the application's service,
     * falling back from serviceId to serviceCategory. If the process is bound
     * but not yet deployed and a BPMN resource is available on the classpath,
     * it is auto-deployed (standard practice is a business analyst deploying
     * via Camunda Modeler; auto-deploy only helps for bundled resources).
     */
    public Optional<WorkflowDefinition> resolveDefinition(CitizenApplication application) {
        Optional<ServiceWorkflowBinding> binding = resolveBinding(application);
        if (binding.isEmpty()) {
            log.warn("No workflow binding for serviceId='{}' serviceCategory='{}'; " +
                            "application {} will be stored without a workflow instance",
                    application.getServiceId(), application.getServiceCategory(),
                    application.getApplicationNumber());
            return Optional.empty();
        }

        ServiceWorkflowBinding bound = binding.get();
        Optional<WorkflowDefinition> deployed =
                definitionRepository.findLatestByBpmnProcessId(bound.getBpmnProcessId());

        if (deployed.isEmpty()) {
            deployed = autoDeployIfResourceAvailable(bound);
        }

        deployed.ifPresent(definition -> refreshProcessDefinitionKey(bound, definition));
        return deployed;
    }

    public Optional<ServiceWorkflowBinding> resolveBinding(CitizenApplication application) {
        if (application.getServiceId() != null) {
            Optional<ServiceWorkflowBinding> byId =
                    bindingRepository.findByServiceId(application.getServiceId());
            if (byId.isPresent()) {
                return byId.filter(b -> b.isActive() && "ACTIVE".equals(b.getLifecycleStatus()));
            }
        }
        if (application.getServiceCategory() != null) {
            return bindingRepository.findByServiceCategory(application.getServiceCategory())
                    .filter(b -> b.isActive() && "ACTIVE".equals(b.getLifecycleStatus()));
        }
        return Optional.empty();
    }

    public ServiceWorkflowBinding bind(
            UUID serviceId,
            String serviceName,
            String serviceCategory,
            String bpmnProcessId
    ) {
        ServiceWorkflowBinding binding = bindingRepository.findByServiceId(serviceId).orElseGet(
                () -> ServiceWorkflowBinding.builder().serviceId(serviceId).build());

        ServiceWorkflowBinding updated = ServiceWorkflowBinding.builder()
                .id(binding.getId())
                .serviceId(serviceId)
                .serviceName(serviceName)
                .serviceCategory(serviceCategory)
                .bpmnProcessId(bpmnProcessId)
                .processDefinitionKey(binding.getProcessDefinitionKey())
                .active(true)
                .lifecycleStatus(binding.getLifecycleStatus() != null
                        ? binding.getLifecycleStatus() : "ACTIVE")
                .createdAt(binding.getCreatedAt())
                .updatedAt(LocalDateTime.now())
                .build();

        ServiceWorkflowBinding saved = bindingRepository.save(updated);

        definitionRepository.findLatestByBpmnProcessId(bpmnProcessId)
                .ifPresent(definition -> refreshProcessDefinitionKey(saved, definition));

        return saved;
    }

    public List<ServiceWorkflowBinding> listAll() {
        return bindingRepository.findAll();
    }

    public void updateLifecycleStatus(UUID id, String lifecycleStatus) {
        bindingRepository.findById(id).ifPresent(binding -> {
            bindingRepository.save(ServiceWorkflowBinding.builder()
                    .id(binding.getId())
                    .serviceId(binding.getServiceId())
                    .serviceName(binding.getServiceName())
                    .serviceCategory(binding.getServiceCategory())
                    .bpmnProcessId(binding.getBpmnProcessId())
                    .processDefinitionKey(binding.getProcessDefinitionKey())
                    .active(binding.isActive())
                    .lifecycleStatus(lifecycleStatus)
                    .createdAt(binding.getCreatedAt())
                    .updatedAt(LocalDateTime.now())
                    .build());
        });
    }

    public void delete(UUID id) {
        bindingRepository.deleteById(id);
    }

    private Optional<WorkflowDefinition> autoDeployIfResourceAvailable(ServiceWorkflowBinding bound) {
        String resource = findResource(bound.getBpmnProcessId());
        if (resource == null) {
            log.warn("Process '{}' is bound for service '{}' but not deployed and no " +
                            "BPMN resource is available; a business analyst must deploy it",
                    bound.getBpmnProcessId(), bound.getServiceId());
            return Optional.empty();
        }

        ClassPathResource classPathResource = new ClassPathResource(resource);
        if (!classPathResource.exists()) {
            log.warn("Configured BPMN resource '{}' not found on classpath; skipping auto-deploy",
                    resource);
            return Optional.empty();
        }

        try (var in = classPathResource.getInputStream()) {
            byte[] bpmnBytes = in.readAllBytes();
            String fileName = resource.substring(resource.lastIndexOf('/') + 1);
            DeployedWorkflowDefinition deployed =
                    workflowEngine.deploy(bpmnBytes, fileName);
            WorkflowDefinition definition = definitionRepository.findByProcessDefinitionKey(deployed.processDefinitionKey())
                    .or(() -> Optional.ofNullable(persist(deployed)))
                    .orElse(null);
            if (definition != null) {
                processDefinitionMetadataService.register(
                        bpmnBytes,
                        deployed.bpmnProcessId(),
                        deployed.processDefinitionKey(),
                        deployed.version(),
                        fileName,
                        null
                );
            }
            return Optional.ofNullable(definition);
        } catch (IOException ex) {
            log.warn("Could not auto-deploy BPMN resource '{}': {}", resource, ex.getMessage());
            return Optional.empty();
        }
    }

    private WorkflowDefinition persist(DeployedWorkflowDefinition deployed) {
        WorkflowDefinition definition = WorkflowDefinition.builder()
                .bpmnProcessId(deployed.bpmnProcessId())
                .processDefinitionKey(deployed.processDefinitionKey())
                .version(deployed.version())
                .resourceName(deployed.resourceName())
                .build();
        return definitionRepository.save(definition);
    }

    private void refreshProcessDefinitionKey(ServiceWorkflowBinding bound, WorkflowDefinition definition) {
        if (bound.getProcessDefinitionKey() == null
                || !bound.getProcessDefinitionKey().equals(definition.getProcessDefinitionKey())) {
            bindingRepository.save(ServiceWorkflowBinding.builder()
                    .id(bound.getId())
                    .serviceId(bound.getServiceId())
                    .serviceName(bound.getServiceName())
                    .serviceCategory(bound.getServiceCategory())
                    .bpmnProcessId(bound.getBpmnProcessId())
                    .processDefinitionKey(definition.getProcessDefinitionKey())
                    .active(true)
                    .lifecycleStatus(bound.getLifecycleStatus() != null
                            ? bound.getLifecycleStatus() : "ACTIVE")
                    .createdAt(bound.getCreatedAt())
                    .updatedAt(LocalDateTime.now())
                    .build());
        }
    }

    private String findResource(String bpmnProcessId) {
        return workflowProperties.getProcessDefinitions().stream()
                .filter(p -> bpmnProcessId.equals(p.getBpmnProcessId()))
                .map(WorkflowProperties.ProcessDefinition::getResource)
                .filter(r -> r != null && !r.isBlank())
                .findFirst()
                .orElseGet(() -> workflowProperties.getAutoDeployResource());
    }

    private UUID stableServiceId(String serviceCategory) {
        return UUID.nameUUIDFromBytes(
                ("service-category:" + serviceCategory).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}

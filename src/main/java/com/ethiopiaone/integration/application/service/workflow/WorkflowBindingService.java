package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.PublicServiceRepository;
import com.ethiopiaone.integration.application.port.out.ServiceWorkflowBindingRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowDefinitionRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowEngine;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.DeployedWorkflowDefinition;
import com.ethiopiaone.integration.domain.model.PublicService;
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
 * the {@code service_workflow_binding} table in sync with deployed definitions.
 * One service -> one process.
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
    private final PublicServiceRepository serviceRepository;

    /**
     * Read-only presence check: verifies that every configured process definition
     * already has a {@code service_workflow_binding} row and warns about the ones
     * that do not. Per the runtime requirement this never inserts or updates rows —
     * bindings are created through the admin API, not at boot — and a missing
     * binding is a configuration problem to surface, never a reason to fail
     * startup.
     */
    public void seedFromConfig() {
        for (WorkflowProperties.ProcessDefinition configured : workflowProperties.getProcessDefinitions()) {
            Optional<ServiceWorkflowBinding> existing =
                    configured.getServiceId() != null
                            ? bindingRepository.findByServiceId(configured.getServiceId())
                            : bindingRepository.findByServiceCategory(configured.getServiceCategory());

            if (existing.isEmpty()) {
                log.warn("No service_workflow_binding row for configured process '{}' "
                                + "(serviceId='{}' serviceCategory='{}'); create it via the admin API "
                                + "before applications can be dispatched to this process",
                        configured.getBpmnProcessId(),
                        configured.getServiceId(),
                        configured.getServiceCategory());
            }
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
                .packageId(binding.getPackageId())
                .serviceType(binding.getServiceType())
                .createdAt(binding.getCreatedAt())
                .updatedAt(LocalDateTime.now())
                .build();

        ServiceWorkflowBinding saved = bindingRepository.save(updated);

        definitionRepository.findLatestByBpmnProcessId(bpmnProcessId)
                .ifPresent(definition -> refreshProcessDefinitionKey(saved, definition));

        return saved;
    }

    /**
     * Binds a catalog service to an authored Process Model package (P3): the
     * write behind {@code POST /api/v1/packages/{id}/service-binding}.
     *
     * <p>Upserts the service's {@code service_workflow_binding} row so it
     * carries {@code package_id} and {@code bpmn_process_id = <definition
     * key>}. The definition key (not the raw BPMN {@code <process id>}) is
     * what custom-engine routing matches a bound service on
     * ({@code findLatestActive(bpmnProcessId)}), and {@code package_id} is
     * what makes {@code FormSchemaService.resolveFromDb}'s package-scoped path
     * — binding &rarr; PUBLISHED package &rarr; {@code form_definition} —
     * fire for the first time.</p>
     *
     * <p>Everything else about an existing row is preserved: name, category,
     * service type, prior Camunda definition key and lifecycle status all
     * survive, because the 21 legacy rows are exactly what this endpoint is
     * expected to repoint rather than replace. A brand-new row takes its name
     * from the catalog and defaults to active/ACTIVE, mirroring {@link #bind}.</p>
     *
     * <p>The service must exist in {@code public_service} — the same A1 anchor
     * rule a form is held to. There is no foreign key on
     * {@code service_workflow_binding.service_id} yet, so without this check a
     * typo'd id would store a routing row that silently resolves for nobody.</p>
     */
    public ServiceWorkflowBinding bindPackage(UUID serviceId, Long packageId, String bpmnProcessId) {
        if (serviceId == null) {
            throw new CustomWorkflowException("serviceId is required; a package is bound to one"
                    + " catalog service");
        }
        if (packageId == null) {
            throw new CustomWorkflowException("packageId is required; a binding must point at the"
                    + " package whose definition it routes to");
        }
        if (bpmnProcessId == null || bpmnProcessId.isBlank()) {
            throw new CustomWorkflowException("bpmnProcessId (the package's definition key) is"
                    + " required; service_workflow_binding.bpmn_process_id is NOT NULL");
        }
        PublicService catalogService = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new CustomWorkflowException(
                        "No public_service row for " + serviceId + ". Create the catalog service first with"
                                + " POST /api/v1/catalog/services, then bind the package to it."));

        ServiceWorkflowBinding existing = bindingRepository.findByServiceId(serviceId).orElse(null);

        ServiceWorkflowBinding updated = ServiceWorkflowBinding.builder()
                .id(existing == null ? null : existing.getId())
                .serviceId(serviceId)
                .serviceName(existing != null && existing.getServiceName() != null
                        ? existing.getServiceName()
                        : catalogService.getName())
                .serviceCategory(existing == null ? null : existing.getServiceCategory())
                .bpmnProcessId(bpmnProcessId)
                .processDefinitionKey(existing == null ? null : existing.getProcessDefinitionKey())
                .active(true)
                .lifecycleStatus(existing != null && existing.getLifecycleStatus() != null
                        ? existing.getLifecycleStatus()
                        : "ACTIVE")
                .packageId(packageId)
                .serviceType(existing == null ? null : existing.getServiceType())
                .createdAt(existing == null ? null : existing.getCreatedAt())
                .updatedAt(LocalDateTime.now())
                .build();

        ServiceWorkflowBinding saved = bindingRepository.save(updated);
        log.info("Bound service {} to package {} via definition key '{}' (was bpmn_process_id '{}')",
                serviceId, packageId, bpmnProcessId,
                existing == null ? null : existing.getBpmnProcessId());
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
                    .packageId(binding.getPackageId())
                    .serviceType(binding.getServiceType())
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
                    .packageId(bound.getPackageId())
                    .serviceType(bound.getServiceType())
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
}

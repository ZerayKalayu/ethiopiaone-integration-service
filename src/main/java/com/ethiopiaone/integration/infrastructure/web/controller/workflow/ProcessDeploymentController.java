package com.ethiopiaone.integration.infrastructure.web.controller.workflow;

import com.ethiopiaone.integration.application.service.catalog.PublicServiceService;
import com.ethiopiaone.integration.application.service.workflow.AdminAuditService;
import com.ethiopiaone.integration.application.service.workflow.ProcessDefinitionMetadataService;
import com.ethiopiaone.integration.application.service.workflow.WorkflowBindingService;
import com.ethiopiaone.integration.application.service.workflow.WorkflowEngineService;
import com.ethiopiaone.integration.domain.model.PublicService;
import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;
import com.ethiopiaone.integration.domain.model.WorkflowDefinition;
import com.ethiopiaone.integration.infrastructure.persistence.entity.ProcessDefinitionMetadataJpaEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/processes")
@RequiredArgsConstructor
public class ProcessDeploymentController {

    private final ProcessDefinitionMetadataService metadataService;
    private final WorkflowBindingService bindingService;
    private final WorkflowEngineService workflowEngineService;
    private final PublicServiceService publicServiceService;
    private final AdminAuditService auditService;

    /**
     * Deploys an uploaded BPMN (or DMN) to the engine, registers captured
     * metadata, and optionally explicitly binds the deployed process to a
     * public service chosen by the admin. Records an audit trail.
     */
    @PostMapping(value = "/deploy", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> deploy(
            @RequestPart("file") MultipartFile file,
            @RequestParam(value = "serviceId", required = false) String serviceId
    ) throws IOException {
        String resourceName = file.getOriginalFilename() != null
                ? file.getOriginalFilename()
                : "workflow.bpmn";
        log.info("Admin deploy of '{}' ({} bytes) for service '{}'",
                resourceName, file.getSize(), serviceId);

        WorkflowDefinition definition = workflowEngineService.deploy(
                file.getBytes(), resourceName);

        auditService.record(AdminAuditService.ACTION_DEPLOY,
                AdminAuditService.TYPE_PROCESS,
                definition.getBpmnProcessId(),
                "deployed '" + resourceName + "' version " + definition.getVersion());

        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("bpmnProcessId", definition.getBpmnProcessId());
        result.put("processDefinitionKey", definition.getProcessDefinitionKey());
        result.put("version", definition.getVersion());
        result.put("resourceName", resourceName);

        if (serviceId != null && !serviceId.isBlank()) {
            PublicService svc = publicServiceService.get(UUID.fromString(serviceId));
            ServiceWorkflowBinding bound = bindingService.bind(
                    svc.getId(),
                    svc.getName(),
                    svc.getCode() != null ? svc.getCode() : svc.getName(),
                    definition.getBpmnProcessId());
            result.put("bindingId", bound.getId().toString());
            auditService.record(AdminAuditService.ACTION_BIND,
                    AdminAuditService.TYPE_BINDING,
                    svc.getId().toString(),
                    "bound service '" + svc.getName() + "' to process '" +
                            definition.getBpmnProcessId() + "'");
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> listProcesses() {
        List<String> processIds = metadataService.listDistinctProcessIds();
        List<Map<String, Object>> result = processIds.stream().map(pid -> {
            var latest = metadataService.findLatestVersion(pid);
            List<ProcessDefinitionMetadataJpaEntity> tasks =
                    metadataService.listByBpmnProcessIdAndVersion(pid,
                            latest.map(ProcessDefinitionMetadataJpaEntity::getVersion).orElse(0));
            Map<String, Object> row = new java.util.LinkedHashMap<>();
            row.put("bpmnProcessId", pid);
            row.put("version", latest.map(ProcessDefinitionMetadataJpaEntity::getVersion).orElse(0));
            row.put("processDefinitionKey", latest.map(ProcessDefinitionMetadataJpaEntity::getProcessDefinitionKey).orElse(0L));
            row.put("deploymentStatus", latest.map(ProcessDefinitionMetadataJpaEntity::getDeploymentStatus).orElse("DEPLOYED"));
            row.put("resourceName", latest.map(e -> e.getResourceName() != null ? e.getResourceName() : "").orElse(""));
            latest.ifPresent(e -> row.put("deployedAt", e.getDeployedAt()));
            row.put("taskCount", tasks.size());
            return row;
        }).toList();
        return ResponseEntity.ok(result);
    }

    @PutMapping("/{bpmnProcessId}/status")
    public ResponseEntity<Map<String, String>> updateDeploymentStatus(
            @PathVariable String bpmnProcessId,
            @RequestBody Map<String, String> body
    ) {
        String status = body.get("status");
        if (status == null || (!status.equals("DEPLOYED") && !status.equals("ACTIVE") && !status.equals("RETIRED"))) {
            return ResponseEntity.badRequest().body(Map.of("error", "Status must be DEPLOYED, ACTIVE, or RETIRED"));
        }
        metadataService.updateDeploymentStatus(bpmnProcessId, status);
        auditService.record(AdminAuditService.ACTION_PROCESS_STATUS,
                AdminAuditService.TYPE_PROCESS,
                bpmnProcessId,
                "process deployment status set to " + status);
        return ResponseEntity.ok(Map.of("status", status));
    }

    @GetMapping("/{bpmnProcessId}/metadata")
    public ResponseEntity<List<Map<String, Object>>> getProcessMetadata(
            @PathVariable String bpmnProcessId
    ) {
        var latest = metadataService.findLatestVersion(bpmnProcessId);
        if (latest.isEmpty()) {
            return ResponseEntity.ok(List.of());
        }
        List<ProcessDefinitionMetadataJpaEntity> rows =
                metadataService.listByBpmnProcessIdAndVersion(bpmnProcessId, latest.get().getVersion());
        List<Map<String, Object>> result = rows.stream().map(e -> {
            List<String> groups = new java.util.ArrayList<>();
            if (e.getCandidateGroups() != null && !e.getCandidateGroups().isBlank()) {
                for (String part : e.getCandidateGroups().split(",")) {
                    String trimmed = part.trim();
                    if (!trimmed.isEmpty() && !groups.contains(trimmed)) {
                        groups.add(trimmed);
                    }
                }
            }
            return Map.of(
                    "elementId", e.getElementId(),
                    "taskName", e.getTaskName() == null ? "" : e.getTaskName(),
                    "candidateGroups", groups,
                    "formId", e.getFormId() == null ? "" : e.getFormId()
            );
        }).toList();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/bindings")
    public ResponseEntity<List<Map<String, Object>>> listBindings() {
        var bindings = bindingService.listAll();
        var result = bindings.stream().<Map<String, Object>>map(b -> {
            Map<String, Object> row = new java.util.LinkedHashMap<>();
            row.put("id", b.getId().toString());
            row.put("serviceId", b.getServiceId().toString());
            row.put("serviceName", b.getServiceName() != null ? b.getServiceName() : "");
            row.put("bpmnProcessId", b.getBpmnProcessId());
            row.put("processDefinitionKey", b.getProcessDefinitionKey() != null ? b.getProcessDefinitionKey() : 0L);
            row.put("active", b.isActive());
            row.put("lifecycleStatus", b.getLifecycleStatus() != null ? b.getLifecycleStatus() : "ACTIVE");
            row.put("createdAt", b.getCreatedAt() != null ? b.getCreatedAt().toString() : "");
            return row;
        }).toList();
        return ResponseEntity.ok(result);
    }

    @PutMapping("/bindings/{id}/status")
    public ResponseEntity<Map<String, String>> updateBindingStatus(
            @PathVariable String id,
            @RequestBody Map<String, String> body
    ) {
        String status = body.get("status");
        if (status == null || (!status.equals("DRAFT") && !status.equals("ACTIVE") && !status.equals("INACTIVE"))) {
            return ResponseEntity.badRequest().body(Map.of("error", "Status must be DRAFT, ACTIVE, or INACTIVE"));
        }
        var all = bindingService.listAll();
        var binding = all.stream()
                .filter(b -> b.getId().toString().equals(id))
                .findFirst();
        if (binding.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        bindingService.updateLifecycleStatus(binding.get().getId(), status);
        auditService.record(AdminAuditService.ACTION_BINDING_STATUS,
                AdminAuditService.TYPE_BINDING,
                binding.get().getId().toString(),
                "binding lifecycle status set to " + status +
                        " (service '" + binding.get().getServiceName() + "' -> '" +
                        binding.get().getBpmnProcessId() + "')");
        return ResponseEntity.ok(Map.of("status", status));
    }

    @GetMapping("/audit")
    public ResponseEntity<List<Map<String, Object>>> recentAudit() {
        List<Map<String, Object>> rows = auditService.recent(50).stream().map(a -> {
            Map<String, Object> row = new java.util.LinkedHashMap<>();
            row.put("id", a.getId());
            row.put("actor", a.getActor());
            row.put("action", a.getAction());
            row.put("targetType", a.getTargetType());
            row.put("targetId", a.getTargetId());
            row.put("detail", a.getDetail());
            row.put("createdAt", a.getCreatedAt() != null ? a.getCreatedAt().toString() : "");
            return row;
        }).toList();
        return ResponseEntity.ok(rows);
    }
}

package com.ethiopiaone.integration.infrastructure.web.controller.workflow;

import com.ethiopiaone.integration.application.service.workflow.WorkflowEngineService;
import com.ethiopiaone.integration.application.service.workflow.ProcessDefinitionCaptureService;
import com.ethiopiaone.integration.application.service.workflow.ProcessDefinitionMetadataService;
import com.ethiopiaone.integration.domain.model.WorkflowDefinition;
import com.ethiopiaone.integration.infrastructure.persistence.entity.ProcessDefinitionMetadataJpaEntity;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowDefinitionResponse;
import com.ethiopiaone.integration.infrastructure.web.mapper.WorkflowWebMapper;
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

@Slf4j
@RestController
@RequestMapping("/api/v1/workflows/definitions")
@RequiredArgsConstructor
public class WorkflowDeploymentController {

    private final WorkflowEngineService workflowEngineService;
    private final ProcessDefinitionMetadataService processDefinitionMetadataService;
    private final WorkflowWebMapper mapper;
    private final ProcessDefinitionCaptureService processDefinitionCaptureService;

    @PostMapping(value = "/deploy", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<WorkflowDefinitionResponse> deploy(
            @RequestPart("file") MultipartFile file
    ) throws IOException {
        log.info("Deploying workflow definition from file '{}' ({} bytes)",
                file.getOriginalFilename(), file.getSize());

        WorkflowDefinition definition = workflowEngineService.deploy(
                file.getBytes(),
                file.getOriginalFilename() != null
                        ? file.getOriginalFilename()
                        : "workflow.bpmn"
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(mapper.toDefinitionResponse(definition));
    }

    /**
     * Captures process definitions that were deployed to the engine externally
     * (e.g. by a client via Camunda Operate / Modeler) into the local mirror,
     * optionally auto-binding them to a service.
     */
    @PostMapping("/sync")
    public ResponseEntity<Map<String, Object>> sync() {
        int captured = processDefinitionCaptureService.sync();
        return ResponseEntity.ok(Map.of("captured", captured));
    }

    /**
     * Dry-run: lists engine process definitions that are not yet locally
     * captured. Useful to preview what a {@code POST /sync} would do.
     */
    @GetMapping("/pending")
    public ResponseEntity<List<?>> pending() {
        return ResponseEntity.ok(processDefinitionCaptureService.pending());
    }

    @GetMapping
    public ResponseEntity<List<WorkflowDefinitionResponse>> getAll() {
        return ResponseEntity.ok(
                mapper.toDefinitionResponses(
                        workflowEngineService.getAllDefinitions()
                )
        );
    }

    @GetMapping("/{bpmnProcessId}/latest")
    public ResponseEntity<WorkflowDefinitionResponse> getLatest(
            @PathVariable String bpmnProcessId
    ) {
        return ResponseEntity.ok(
                mapper.toDefinitionResponse(
                        workflowEngineService.getLatestDefinition(bpmnProcessId)
                )
        );
    }

    @GetMapping("/{bpmnProcessId}/metadata")
    public ResponseEntity<List<Map<String, Object>>> getMetadata(
            @PathVariable String bpmnProcessId
    ) {
        List<Map<String, Object>> rows = processDefinitionMetadataService
                .listByBpmnProcessId(bpmnProcessId)
                .stream()
                .map(this::toRow)
                .toList();
        return ResponseEntity.ok(rows);
    }

    @GetMapping("/metadata")
    public ResponseEntity<List<Map<String, Object>>> getAllMetadata() {
        List<Map<String, Object>> rows = processDefinitionMetadataService.listAll()
                .stream()
                .map(this::toRow)
                .toList();
        return ResponseEntity.ok(rows);
    }

    private Map<String, Object> toRow(ProcessDefinitionMetadataJpaEntity e) {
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
                "formId", e.getFormId() == null ? "" : e.getFormId(),
                "version", e.getVersion(),
                "processDefinitionKey", e.getProcessDefinitionKey(),
                "resourceName", e.getResourceName() == null ? "" : e.getResourceName()
        );
    }
}

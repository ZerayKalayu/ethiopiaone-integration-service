package com.ethiopiaone.integration.infrastructure.web.controller.workflow;

import com.ethiopiaone.integration.application.service.workflow.WorkflowEngineService;
import com.ethiopiaone.integration.domain.model.WorkflowDefinition;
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

@Slf4j
@RestController
@RequestMapping("/api/v1/workflows/definitions")
@RequiredArgsConstructor
public class WorkflowDeploymentController {

    private final WorkflowEngineService workflowEngineService;
    private final WorkflowWebMapper mapper;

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
}

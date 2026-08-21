package com.ethiopiaone.integration.infrastructure.web.controller.workflow;

import com.ethiopiaone.integration.application.port.out.WorkflowEngine;
import com.ethiopiaone.integration.application.port.out.WorkflowInstanceRepository;
import com.ethiopiaone.integration.application.service.workflow.WorkflowTaskService;
import com.ethiopiaone.integration.domain.enums.WorkflowInstanceStatus;
import com.ethiopiaone.integration.domain.exception.WorkflowInstanceNotFoundException;
import com.ethiopiaone.integration.domain.model.EngineIncident;
import com.ethiopiaone.integration.domain.model.StartedWorkflowInstance;
import com.ethiopiaone.integration.domain.model.WorkflowInstance;
import com.ethiopiaone.integration.domain.model.WorkflowTask;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.StartWorkflowInstanceRequest;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.StartWorkflowInstanceResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowInstanceResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowTaskResponse;
import com.ethiopiaone.integration.infrastructure.web.mapper.WorkflowWebMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.ArrayList;

@Slf4j
@RestController
@RequestMapping("/api/v1/workflows/instances")
@RequiredArgsConstructor
public class WorkflowInstanceController {

    private final WorkflowEngine workflowEngine;
    private  final WorkflowTaskService workflowTaskService;
    private final WorkflowInstanceRepository instanceRepository;
    private final WorkflowWebMapper mapper;

    @PostMapping
    public ResponseEntity<StartWorkflowInstanceResponse> start(
            @Valid @RequestBody StartWorkflowInstanceRequest request
    ) {
        log.info("Starting workflow instance. bpmnProcessId={} businessKey={}",
                request.bpmnProcessId(), request.businessKey());

        StartedWorkflowInstance started = workflowEngine.startInstance(
                request.bpmnProcessId(),
                request.variables() != null ? request.variables() : java.util.Map.of()
        );

        WorkflowInstance instance = instanceRepository.save(
                WorkflowInstance.builder()
                        .processInstanceKey(started.processInstanceKey())
                        .bpmnProcessId(started.bpmnProcessId())
                        .processDefinitionKey(started.processDefinitionKey())
                        .businessKey(request.businessKey())
                        .correlationId(UUID.randomUUID())
                        .status(WorkflowInstanceStatus.ACTIVE)
                        .variables(request.variables())
                        .build()
        );

        log.info("Workflow instance started: key={} businessKey={}",
                instance.getProcessInstanceKey(), instance.getBusinessKey());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(mapper.toStartResponse(started));
    }

    @GetMapping
    public ResponseEntity<List<WorkflowInstanceResponse>> getAll() {
        return ResponseEntity.ok(
                mapper.toInstanceResponses(instanceRepository.findAll())
        );
    }

    @GetMapping("/{processInstanceKey}")
    public ResponseEntity<WorkflowInstanceResponse> getByKey(
            @PathVariable long processInstanceKey
    ) {
        WorkflowInstance instance = instanceRepository
                .findByProcessInstanceKey(processInstanceKey)
                .orElseThrow(() ->
                        new WorkflowInstanceNotFoundException(processInstanceKey));

        return ResponseEntity.ok(mapper.toInstanceResponse(instance));
    }

    @GetMapping("/business-key/{businessKey}")
    public ResponseEntity<WorkflowInstanceResponse> getByBusinessKey(
            @PathVariable String businessKey
    ) {
        WorkflowInstance instance = instanceRepository
                .findByBusinessKey(businessKey)
                .orElseThrow(() ->
                        new WorkflowInstanceNotFoundException(businessKey));

        return ResponseEntity.ok(mapper.toInstanceResponse(instance));
    }


    // NEW: the missing bridge. Given a processInstanceKey (which is what Camunda
    // Operate / Zeebe always shows you), find the currently open task(s) for it —
    // regardless of whether the instance was started through this API or directly
    // in the engine. This is what you're missing for Postman testing right now.
    @GetMapping("/{processInstanceKey}/tasks")
    public ResponseEntity<List<WorkflowTaskResponse>> getOpenTasksForInstance(
            @PathVariable long processInstanceKey
    ) {
        List<WorkflowTask> tasks =
                workflowTaskService.getOpenTasksForProcessInstance(processInstanceKey);

        return ResponseEntity.ok(mapper.toTaskResponses(tasks));
    }

    @GetMapping("/{processInstanceKey}/incidents")
    public ResponseEntity<List<EngineIncident>> getIncidents(
            @PathVariable long processInstanceKey
    ) {
        return ResponseEntity.ok(workflowTaskService.getIncidents(processInstanceKey));
    }

    @PostMapping("/{processInstanceKey}/resolve")
    public ResponseEntity<Void> resolveIncident(
            @PathVariable long processInstanceKey,
            @RequestBody Map<String, Object> body
    ) {
        @SuppressWarnings("unchecked")
        Map<String, Object> variables = body.containsKey("variables")
                ? (Map<String, Object>) body.get("variables")
                : java.util.Map.of();

        log.info("Resolving incident on process instance {} with variables: {}",
                processInstanceKey, variables.keySet());
        workflowTaskService.resolveIncident(processInstanceKey, variables);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{processInstanceKey}/adopt")
    public ResponseEntity<WorkflowInstanceResponse> adoptInstance(
            @PathVariable long processInstanceKey
    ) {
        log.info("Adopting orphaned engine instance {}", processInstanceKey);
        WorkflowInstance instance = workflowTaskService.adoptInstance(processInstanceKey);
        return ResponseEntity.ok(mapper.toInstanceResponse(instance));
    }

    @PostMapping("/adopt-bulk")
    public ResponseEntity<List<WorkflowInstanceResponse>> adoptBulk(
            @RequestBody List<Long> processInstanceKeys
    ) {
        log.info("Bulk adopting {} engine instances", processInstanceKeys.size());
        List<WorkflowInstanceResponse> results = new ArrayList<>();
        for (Long key : processInstanceKeys) {
            try {
                WorkflowInstance instance = workflowTaskService.adoptInstance(key);
                results.add(mapper.toInstanceResponse(instance));
            } catch (Exception ex) {
                log.warn("Failed to adopt instance {}: {}", key, ex.getMessage());
            }
        }
        return ResponseEntity.ok(results);
    }
}

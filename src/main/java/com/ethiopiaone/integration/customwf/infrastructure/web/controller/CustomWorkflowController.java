package com.ethiopiaone.integration.customwf.infrastructure.web.controller;

import com.ethiopiaone.integration.customwf.application.service.CustomWorkflowEngineService;
import com.ethiopiaone.integration.customwf.application.service.CustomWfProcessQueryService;
import com.ethiopiaone.integration.customwf.application.service.CustomWfTasklistQueryService;
import com.ethiopiaone.integration.customwf.application.service.dto.CustomWfProcessSummary;
import com.ethiopiaone.integration.customwf.application.service.dto.FlowNodeRow;
import com.ethiopiaone.integration.customwf.application.service.dto.InstanceRow;
import com.ethiopiaone.integration.customwf.application.service.dto.ProcessRow;
import com.ethiopiaone.integration.customwf.application.service.dto.TasklistProcessRow;
import com.ethiopiaone.integration.customwf.application.service.dto.TasklistTaskRow;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDefinitionRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceTransitionRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfTaskRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfTokenRepository;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfTaskState;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfEventNotifier;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDefinition;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstance;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfTask;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.BpmnDiagramLayoutEngine;
import com.ethiopiaone.integration.customwf.infrastructure.web.dto.CustomWfTaskClaimRequest;
import com.ethiopiaone.integration.application.service.ApplicationFeedbackService;
import com.ethiopiaone.integration.application.service.CitizenApplicationService;
import com.ethiopiaone.integration.domain.model.CitizenApplicationStatus;
import com.ethiopiaone.integration.domain.port.InfoRequestRepositoryPort;
import com.ethiopiaone.integration.domain.port.ApplicationCommentRepositoryPort;
import com.ethiopiaone.integration.domain.model.ApplicationComment;
import com.ethiopiaone.integration.domain.model.InfoRequest;
import java.time.LocalDateTime;
import com.ethiopiaone.integration.customwf.infrastructure.web.dto.CustomWfRequestInfoRequest;
import com.ethiopiaone.integration.customwf.infrastructure.web.dto.CustomWfRequestInfoRequest;
import com.ethiopiaone.integration.application.service.workflow.CustomWorkflowDomainAdvancementService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * REST root for the custom workflow engine. All routes are namespaced under
 * /api/v1/custom-workflows/** so they never collide with the legacy
 * /api/v1/workflows/** endpoints.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/custom-workflows")
@RequiredArgsConstructor
public class CustomWorkflowController {

    private final CustomWorkflowEngineService engine;
    private final CustomWfProcessQueryService processQueryService;
    private final CustomWfTasklistQueryService tasklistQueryService;
    private final CustomWfDefinitionRepository definitionRepository;
    private final CustomWfInstanceRepository instanceRepository;
    private final ApplicationFeedbackService feedbackService;
    private final CitizenApplicationService citizenApplicationService;
    private final InfoRequestRepositoryPort infoRequestRepository;
    private final ApplicationCommentRepositoryPort commentRepository;
    private final CustomWfTokenRepository tokenRepository;
    private final CustomWfEventNotifier eventNotifier;
    private final CustomWfInstanceTransitionRepository transitionRepository;
    private final BpmnDiagramLayoutEngine diagramLayoutEngine;
    private final CustomWorkflowDomainAdvancementService domainAdvancement;

    // ---------- Definitions ----------

    @PostMapping("/definitions")
    public ResponseEntity<?> deployDefinition(@RequestBody Map<String, Object> body) {
        Object xml = body.get("bpmnXml");
        if (!(xml instanceof String s) || s.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "bpmnXml (BPMN XML string) is required"));
        }
        String key = (String) body.getOrDefault("definitionKey",
                inferDefinitionKey(s));
        String name = (String) body.get("name");
        var def = engine.deploy(key, name, s);
        return ResponseEntity.ok(Map.of(
                "id", def.id(),
                "definitionKey", def.definitionKey(),
                "name", def.name(),
                "version", def.version()));
    }

    @GetMapping("/definitions")
    public ResponseEntity<List<Map<String, Object>>> listDefinitions(
            @RequestParam(required = false, defaultValue = "false") boolean latest) {
        List<CustomWfDefinition> definitions = definitionRepository.findAllDefinitions();
        if (latest) {
            definitions = definitions.stream()
                    .collect(java.util.stream.Collectors.toMap(
                            CustomWfDefinition::definitionKey,
                            d -> d,
                            (a, b) -> a.version() >= b.version() ? a : b))
                    .values().stream()
                    .toList();
        }
        List<Map<String, Object>> rows = definitions.stream()
                .map(d -> Map.<String, Object>of(
                        "id", d.id(),
                        "definitionKey", d.definitionKey(),
                        "name", d.name() == null ? "" : d.name(),
                        "version", d.version(),
                        "active", d.active(),
                        "deployedAt", String.valueOf(d.deployedAt()),
                        "hasXml", d.bpmnXml() != null))
                .toList();
        return ResponseEntity.ok(rows);
    }

    @GetMapping("/definitions/{id}")
    public ResponseEntity<?> getDefinition(@PathVariable Long id) {
        return definitionRepository.findById(id)
                .map(d -> ResponseEntity.ok(Map.of(
                        "id", d.id(),
                        "definitionKey", d.definitionKey(),
                        "bpmnProcessId", d.definitionKey(),
                        "name", d.name() == null ? "" : d.name(),
                        "version", d.version(),
                        "active", d.active(),
                        "deployedAt", String.valueOf(d.deployedAt()),
                        "bpmnXml", d.bpmnXml() == null ? "" : d.bpmnXml())))
                .orElseThrow(() -> new CustomWorkflowException("Definition not found: " + id));
    }

    @GetMapping("/definitions/{id}/xml")
    public ResponseEntity<?> getDefinitionXml(@PathVariable Long id) {
        return definitionRepository.findById(id)
                .map(d -> ResponseEntity.ok(Map.of(
                        "id", d.id(),
                        "definitionKey", d.definitionKey(),
                        "bpmnXml", diagramLayoutEngine.ensureDiagram(d.definitionKey(), d.bpmnXml()))))
                .orElseThrow(() -> new CustomWorkflowException("Definition not found: " + id));
    }

    // ---------- Processes (Operate-style) ----------

    /**
     * Operate-style Processes list: one row per deployed definition version with
     * its instance/incident counters. Filters mirror Operate's Processes page
     * (Name / Version / Flow Node) plus the active/incidents toggles.
     */
    @GetMapping("/processes")
    public ResponseEntity<List<ProcessRow>> listProcesses(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Integer version,
            @RequestParam(required = false) String flowNode,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Boolean incidents) {
        return ResponseEntity.ok(processQueryService.listProcesses(name, version, flowNode, active, incidents));
    }

    /** Flow nodes of a process, used to populate the "Flow Node" filter criterion. */
    @GetMapping("/processes/{definitionKey}/flow-nodes")
    public ResponseEntity<List<FlowNodeRow>> listFlowNodes(@PathVariable String definitionKey) {
        return ResponseEntity.ok(processQueryService.listFlowNodes(definitionKey));
    }

    /**
     * Process Dashboard summary: running/active/incident/suspended totals across
     * all custom-engine instances (the "N Running Process Instances in total"
     * header + the Active / With-incidents tiles).
     */
    @GetMapping("/processes/summary")
    public ResponseEntity<CustomWfProcessSummary> processSummary() {
        return ResponseEntity.ok(processQueryService.summary());
    }

    /**
     * Modeler "Save draft": persists name + BPMN XML as a working copy in
     * {@code custom_wf_draft} and leaves the deployed {@code custom_wf_definition}
     * row untouched — deployed versions are immutable, so a running instance
     * keeps executing the model it started with. Publishing an edit is the
     * separate {@link #deployDefinition} (POST), which appends a new version.
     * The body is the modeler's current canvas export.
     */
    @PutMapping("/definitions/{id}")
    public ResponseEntity<?> saveDraft(@PathVariable Long id,
                                       @RequestBody Map<String, Object> body) {
        Object xml = body.get("bpmnXml");
        if (!(xml instanceof String s) || s.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "bpmnXml (BPMN XML string) is required"));
        }
        String name = (String) body.get("name");
        var def = engine.saveDraft(id, name, s);
        return ResponseEntity.ok(Map.of(
                "id", def.id(),
                "definitionKey", def.definitionKey(),
                "name", def.name(),
                "version", def.version()));
    }

    /**
     * Modeler "Delete": removes a definition row, but only when no instance (of
     * any status) still references it — the engine's {@code deleteDefinition}
     * guard rejects the call with a 400 when an un-deployable definition is
     * still in use, so process history is never orphaned.
     */
    @DeleteMapping("/definitions/{id}")
    public ResponseEntity<?> deleteDefinition(@PathVariable Long id) {
        engine.deleteDefinition(id);
        return ResponseEntity.ok(Map.of("deleted", id));
    }

    // ---------- Instances ----------

    @PostMapping("/instances")
    public ResponseEntity<?> startInstance(@RequestBody Map<String, Object> body) {
        Object defId = body.get("definitionId");
        if (defId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "definitionId is required"));
        }
        Long id = defId instanceof Number n ? n.longValue() : Long.parseLong(String.valueOf(defId));
        String businessKey = (String) body.getOrDefault("businessKey", null);
        Object vars = body.getOrDefault("variables", Map.of());
        if (!(vars instanceof Map)) {
            return ResponseEntity.badRequest().body(Map.of("error", "variables must be an object"));
        }
        @SuppressWarnings("unchecked") Map<String, Object> v = (Map<String, Object>) vars;
        CustomWfInstance instance = engine.startInstance(id, businessKey, v, null);
        return ResponseEntity.ok(Map.of(
                "instanceKey", instance.instanceKey(),
                "definitionKey", instance.definitionKey(),
                "status", instance.status().name(),
                "businessKey", instance.businessKey() == null ? "" : instance.businessKey(),
                "variables", instance.variables()));
    }

    @GetMapping("/instances")
    public ResponseEntity<List<InstanceRow>> listInstances(
            @RequestParam(required = false) String definitionKey,
            @RequestParam(required = false) Integer version,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String flowNode) {
        List<CustomWfInstanceStatus> statuses = parseStates(state);
        return ResponseEntity.ok(processQueryService.findInstanceRows(definitionKey, version, statuses, flowNode));
    }

    /** Accepts a single state (e.g. {@code state=ACTIVE}) or a comma-separated list (e.g. {@code state=ACTIVE,SUSPENDED,INCIDENT}). */
    private static List<CustomWfInstanceStatus> parseStates(String state) {
        if (state == null || state.isBlank()) {
            return List.of();
        }
        try {
            return Arrays.stream(state.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(s -> CustomWfInstanceStatus.valueOf(s.toUpperCase(Locale.ROOT)))
                    .toList();
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown instance state(s): " + state);
        }
    }

    @GetMapping("/instances/{instanceKey}")
    public ResponseEntity<Map<String, Object>> getInstance(@PathVariable String instanceKey) {
        CustomWfInstance instance = instanceRepository.findByInstanceKey(instanceKey)
                .orElseThrow(() -> new CustomWorkflowException("Instance not found: " + instanceKey));
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("instanceKey", instance.instanceKey());
        body.put("definitionId", instance.definitionId());
        body.put("definitionKey", instance.definitionKey());
        body.put("definitionVersion", instance.definitionVersion());
        body.put("status", instance.status().name());
        body.put("businessKey", instance.businessKey() == null ? "" : instance.businessKey());
        body.put("startDate", String.valueOf(instance.startedAt()));
        body.put("endDate", instance.endedAt() == null ? null : String.valueOf(instance.endedAt()));
        body.put("incidentElementId", instance.incidentElementId());
        body.put("incidentMessage", instance.incidentMessage());
        body.put("variables", instance.variables());
        body.put("transitions", transitionRepository.findByInstanceKey(instance.instanceKey()).stream().map(t -> {
            Map<String, Object> row = new java.util.HashMap<>();
            row.put("transition", t.transition().name());
            row.put("fromStatus", t.fromStatus() == null ? null : t.fromStatus().name());
            row.put("toStatus", t.toStatus().name());
            row.put("elementId", t.elementId());
            row.put("message", t.message());
            row.put("occurredAt", String.valueOf(t.occurredAt()));
            return row;
        }).toList());
        body.put("tokens", tokenRepository.findByInstanceKey(instance.id()).stream().map(t -> {
            Map<String, Object> row = new java.util.HashMap<>();
            row.put("id", t.id());
            row.put("elementId", t.elementId());
            row.put("elementType", t.elementType());
            row.put("taskName", t.taskName() == null ? "" : t.taskName());
            row.put("state", t.state().name());
            row.put("branchId", t.branchId() == null ? "" : t.branchId());
            row.put("arrivedAt", String.valueOf(t.arrivedAt()));
            row.put("completedAt", t.completedAt() == null ? null : String.valueOf(t.completedAt()));
            return row;
        }).toList());
        body.put("tasks", taskRepository.findByInstanceKey(instance.id()).stream().map(t -> {
            Map<String, Object> row = new java.util.HashMap<>();
            row.put("id", t.id());
            row.put("elementId", t.elementId());
            row.put("taskName", t.taskName() == null ? "" : t.taskName());
            row.put("assignee", t.assignee() == null ? "" : t.assignee());
            row.put("state", t.state().name());
            row.put("priority", t.priority());
            row.put("candidateGroups", t.candidateGroups() == null ? "" : t.candidateGroups());
            row.put("formId", t.formId() == null ? "" : t.formId());
            row.put("formKey", t.formKey() == null ? "" : t.formKey());
            return row;
        }).toList());
        return ResponseEntity.ok(body);
    }

    @PostMapping("/instances/{instanceKey}/terminate")
    public ResponseEntity<?> terminateInstance(@PathVariable String instanceKey) {
        engine.terminateInstance(instanceKey);
        return ResponseEntity.ok(Map.of("instanceKey", instanceKey, "status", "TERMINATED"));
    }

    @PostMapping("/instances/{instanceKey}/cancel")
    public ResponseEntity<?> cancelInstance(@PathVariable String instanceKey) {
        engine.cancelInstance(instanceKey);
        return ResponseEntity.ok(Map.of("instanceKey", instanceKey, "status", "CANCELED"));
    }

    @PostMapping("/instances/{instanceKey}/suspend")
    public ResponseEntity<?> suspendInstance(@PathVariable String instanceKey) {
        var instance = engine.suspendInstance(instanceKey);
        return ResponseEntity.ok(Map.of("instanceKey", instanceKey, "status", instance.status().name()));
    }

    @PostMapping("/instances/{instanceKey}/resume")
    public ResponseEntity<?> resumeInstance(@PathVariable String instanceKey) {
        var instance = engine.resumeInstance(instanceKey);
        return ResponseEntity.ok(Map.of("instanceKey", instanceKey, "status", instance.status().name()));
    }

    @PostMapping("/instances/{instanceKey}/resolve-incident")
    public ResponseEntity<?> resolveIncident(@PathVariable String instanceKey) {
        var instance = engine.resolveIncident(instanceKey);
        return ResponseEntity.ok(Map.of("instanceKey", instanceKey, "status", instance.status().name()));
    }

    // ---------- Tasks ----------

    /**
     * Atlas Tasklist "Processes" tab: one card per published process (latest
     * version, active preferred) with the fields Camunda's Tasklist shows —
     * name, process id, version, active flag and hasStartForm (drives the
     * "Requires form input" combo filter).
     */
    @GetMapping("/tasklist/processes")
    public ResponseEntity<List<TasklistProcessRow>> tasklistProcesses() {
        return ResponseEntity.ok(tasklistQueryService.listProcessCards());
    }

    /**
     * Atlas Tasklist "Tasks" tab: open tasks (CREATED + ASSIGNED) enriched
     * with process name / business key, ordered by priority DESC then
     * createdAt ASC (FIFO within equal priority).
     */
    @GetMapping("/tasklist/tasks")
    public ResponseEntity<List<TasklistTaskRow>> tasklistTasks() {
        return ResponseEntity.ok(tasklistQueryService.listOpenTasks());
    }

    @GetMapping("/tasks")
    public ResponseEntity<List<Map<String, Object>>> listTasks(
            @RequestParam(required = false, defaultValue = "CREATED") String state) {
        CustomWfTaskState s;
        try {
            s = CustomWfTaskState.valueOf(state.toUpperCase());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
        List<Map<String, Object>> rows = taskRepository.findByState(s).stream()
                .map(t -> Map.<String, Object>of(
                        "id", t.id(),
                        "instanceKey", instanceRepository.findById(t.instanceId())
                                .map(CustomWfInstance::instanceKey).orElse(""),
                        "elementId", t.elementId(),
                        "taskName", t.taskName() == null ? "" : t.taskName(),
                        "assignee", t.assignee() == null ? "" : t.assignee(),
                        "state", t.state().name(),
                        "priority", t.priority(),
                        // Lets a client fetch the bound form (GET /api/v1/forms/{id}
                        // or /by-key/{key}) instead of falling back to a raw variable
                        // box. Empty string rather than null because Map.of rejects
                        // null values.
                        "formId", t.formId() == null ? "" : t.formId(),
                        "formKey", t.formKey() == null ? "" : t.formKey(),
                        "candidateGroups", t.candidateGroups() == null ? "" : t.candidateGroups()))
                .toList();
        return ResponseEntity.ok(rows);
    }

    @PostMapping("/tasks/{taskId}/claim")
    public ResponseEntity<?> claimTask(@PathVariable Long taskId,
                                       @RequestBody(required = false) CustomWfTaskClaimRequest req) {
        String assignee = req == null || req.assignee() == null ? "system" : req.assignee();
        var task = engine.claimTask(taskId, assignee);
        return ResponseEntity.ok(Map.of(
                "id", task.id(),
                "assignee", task.assignee(),
                "state", task.state().name()));
    }

    @PostMapping("/tasks/{taskId}/complete")
    public ResponseEntity<?> completeTask(@PathVariable Long taskId,
                                          @RequestBody(required = false) CustomWfTaskCompleteRequest req) {
        Map<String, Object> variables = req == null ? Map.of() : req.variables();

        // Capture task/instance info BEFORE the engine completes the task,
        // so the domain bridge can resolve applicationNumber + elementId.
        CustomWfTask preTask = taskRepository.findById(taskId).orElse(null);
        String appNumber = null;
        String elementId = null;
        String candidateGroups = null;
        String actor = null;
        if (preTask != null) {
            appNumber = instanceRepository.findById(preTask.instanceId())
                    .map(CustomWfInstance::businessKey).orElse(null);
            elementId = preTask.elementId();
            candidateGroups = preTask.candidateGroups();
            actor = preTask.assignee();
        }

        var instance = engine.completeTask(taskId, variables);

        // Advance citizen application domain (best-effort, engine already advanced)
        if (appNumber != null && elementId != null) {
            try {
                domainAdvancement.advanceAfterCompletion(
                        appNumber, elementId, candidateGroups, actor, variables);
            } catch (Exception ex) {
                log.warn("Citizen domain advancement failed for {}: {}", appNumber, ex.getMessage());
            }
        }

        return ResponseEntity.ok(Map.of(
                "instanceKey", instance.instanceKey(),
                "status", instance.status().name()));
    }

    // ---------- Token stream (SSE) ----------

    @GetMapping(value = "/instances/{instanceKey}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamInstanceEvents(@PathVariable String instanceKey) {
        SseEmitter emitter = new SseEmitter(0L);
        eventNotifier.subscribe(instanceKey, emitter);
        return emitter;
    }

    @ExceptionHandler(CustomWorkflowException.class)
    public ResponseEntity<Map<String, String>> handleCustomWorkflow(CustomWorkflowException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
    }

    private String inferDefinitionKey(String xml) {
        int i = xml.indexOf("processId=\"");
        if (i == -1) {
            i = xml.indexOf("process id=\"");
            if (i == -1) {
                return "custom-process";
            }
            i += "process id=\"".length();
        } else {
            i += "processId=\"".length();
        }
        int j = xml.indexOf('"', i);
        return j == -1 ? "custom-process" : xml.substring(i, j);
    }
}
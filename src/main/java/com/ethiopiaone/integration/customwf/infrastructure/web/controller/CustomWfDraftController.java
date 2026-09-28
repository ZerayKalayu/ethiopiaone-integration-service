package com.ethiopiaone.integration.customwf.infrastructure.web.controller;

import com.ethiopiaone.integration.customwf.application.service.CustomWfDraftService;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDraft;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Modeler draft CRUD. Drafts are the durable, editable working copies; deploying
 * one promotes it to a versioned, immutable
 * {@code custom_wf_definition} row (the engine reads the latter).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/custom-workflows/drafts")
@RequiredArgsConstructor
public class CustomWfDraftController {

    private final CustomWfDraftService draftService;

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> list() {
        return ResponseEntity.ok(draftService.list().stream().map(this::toListRow).toList());
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody Map<String, Object> body) {
        String xml = asString(body.get("bpmnXml"));
        if (xml == null || xml.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "bpmnXml (BPMN XML string) is required"));
        }
        String key = asString(body.get("definitionKey"));
        if (key == null || key.isBlank()) {
            key = inferDefinitionKey(xml);
        }
        String name = asString(body.get("name"));
        return ResponseEntity.ok(toDetail(draftService.create(key, name, xml)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> get(@PathVariable Long id) {
        return ResponseEntity.ok(toDetail(draftService.get(id)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        String name = asString(body.get("name"));
        String xml = asString(body.get("bpmnXml"));
        return ResponseEntity.ok(toDetail(draftService.update(id, name, xml)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        draftService.delete(id);
        return ResponseEntity.ok(Map.of("deleted", id));
    }

    @PostMapping("/{id}/deploy")
    public ResponseEntity<?> deploy(@PathVariable Long id) {
        return ResponseEntity.ok(toDetail(draftService.deploy(id)));
    }

    private Map<String, Object> toListRow(CustomWfDraft d) {
        Map<String, Object> row = new HashMap<>();
        row.put("id", d.id());
        row.put("definitionKey", d.definitionKey());
        row.put("name", d.name() == null ? "" : d.name());
        row.put("deployed", d.isDeployed());
        row.put("deployedDefinitionId", d.deployedDefinitionId());
        row.put("deployedVersion", d.deployedVersion());
        row.put("hasXml", d.bpmnXml() != null && !d.bpmnXml().isBlank());
        row.put("createdAt", d.createdAt() == null ? null : String.valueOf(d.createdAt()));
        row.put("updatedAt", d.updatedAt() == null ? null : String.valueOf(d.updatedAt()));
        return row;
    }

    private Map<String, Object> toDetail(CustomWfDraft d) {
        Map<String, Object> row = toListRow(d);
        row.put("bpmnXml", d.bpmnXml());
        return row;
    }

    private static String asString(Object value) {
        return value instanceof String s ? s : null;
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

    @ExceptionHandler(CustomWorkflowException.class)
    public ResponseEntity<Map<String, String>> handleCustomWorkflow(CustomWorkflowException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
    }
}

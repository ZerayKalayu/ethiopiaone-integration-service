package com.ethiopiaone.integration.customwf.infrastructure.web.controller;

import com.ethiopiaone.integration.customwf.application.service.CustomWfDmnService;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDmn;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The custom engine's DMN store, exposed for the Atlas modeler. The counterpart
 * of {@code POST /custom-workflows/definitions}: a {@code .dmn} document is
 * deployed here, versioned, and becomes callable by decision id from any
 * {@code <businessRuleTask>} the engine runs.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/custom-workflows/dmn")
@RequiredArgsConstructor
public class CustomWfDmnController {

    private final CustomWfDmnService dmnService;

    @PostMapping
    public ResponseEntity<?> deploy(@RequestBody Map<String, Object> body) {
        String xml = asString(body.get("dmnXml"));
        if (xml == null || xml.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "dmnXml (DMN XML string) is required"));
        }
        CustomWfDmn dmn = dmnService.deploy(asString(body.get("dmnKey")), asString(body.get("name")), xml);
        return ResponseEntity.ok(toDetail(dmn));
    }

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> list() {
        return ResponseEntity.ok(dmnService.list().stream().map(this::toListRow).toList());
    }

    /**
     * Creates a new DMN definition (DRAFT). The request body must contain:
     * - dmnXml: the raw DMN XML document
     * - dmnKey: optional graph definitions id (inferred from XML when omitted)
     * - name: optional display name (defaults to the graph name from the XML)
     *
     * <p>This used to be mapped at {@code /dmn} under this {@code /dmn} base
     * path, i.e. {@code POST /dmn/dmn}, and was a byte-for-byte duplicate of
     * {@link #deploy(Map)}. Only one create endpoint is kept.
     */
    @PostMapping("/create")
    public ResponseEntity<CustomWfDmn> createDmn(@RequestBody Map<String, Object> body) {
        String xml = asString(body.get("dmnXml"));
        if (xml == null || xml.isBlank()) {
            return ResponseEntity.badRequest().body(null);
        }
        String dmnKey = asString(body.get("dmnKey"));
        String name = asString(body.get("name"));
        CustomWfDmn dmn = dmnService.deploy(dmnKey, name, xml);
        return ResponseEntity.status(HttpStatus.CREATED).body(dmn);
    }

    @PostMapping("/{id}/publish")
    public ResponseEntity<CustomWfDmn> publishDmn(@PathVariable Long id) {
        CustomWfDmn dmn = dmnService.publish(id);
        return ResponseEntity.ok(dmn);
    }

    /**
     * Every decision id a BPMN {@code <businessRuleTask>} can call right now.
     * The modeler uses this to validate a {@code calledDecision decisionId}
     * before deploying, so a typo surfaces at authoring time rather than as an
     * incident on the first instance that reaches the node.
     */
    @GetMapping("/decisions")
    public ResponseEntity<Map<String, Object>> decisions() {
        List<String> ids = dmnService.callableDecisionIds();
        Map<String, Object> body = new HashMap<>();
        body.put("decisionIds", ids);
        body.put("count", ids.size());
        return ResponseEntity.ok(body);
    }

    @GetMapping("/by-decision/{decisionId}")
    public ResponseEntity<?> byDecisionId(@PathVariable String decisionId) {
        return dmnService.resolve(decisionId)
                .map(dmn -> ResponseEntity.ok(toDetail(dmn)))
                .orElseThrow(() -> new CustomWorkflowException(
                        "No active DMN declares decision '" + decisionId + "'"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> get(@PathVariable Long id) {
        return ResponseEntity.ok(toDetail(dmnService.get(id)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deactivate(@PathVariable Long id) {
        return ResponseEntity.ok(toDetail(dmnService.deactivate(id)));
    }

    private Map<String, Object> toListRow(CustomWfDmn d) {
        Map<String, Object> row = new HashMap<>();
        row.put("id", d.id());
        row.put("dmnKey", d.dmnKey());
        row.put("name", d.name() == null ? "" : d.name());
        row.put("namespace", d.namespace() == null ? "" : d.namespace());
        row.put("version", d.version());
        row.put("active", d.active());
        row.put("status", d.status());
        row.put("decisionIds", d.decisionIds());
        row.put("deployedAt", d.deployedAt() == null ? null : String.valueOf(d.deployedAt()));
        return row;
    }

    private Map<String, Object> toDetail(CustomWfDmn d) {
        Map<String, Object> row = toListRow(d);
        row.put("dmnXml", d.dmnXml());
        return row;
    }

    private static String asString(Object value) {
        return value instanceof String s ? s : null;
    }

    @ExceptionHandler(CustomWorkflowException.class)
    public ResponseEntity<Map<String, String>> handleCustomWorkflow(CustomWorkflowException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> handleConflict(DataIntegrityViolationException e) {
        String msg = e.getMessage() == null ? "" : e.getMessage();
        String body;
        if (msg.contains("uq_custom_wf_dmn_key_published")) {
            body = "Another version is still published; retry";
        } else if (msg.contains("uq_custom_wf_dmn_key_draft")) {
            body = "A draft already exists for this decision";
        } else if (msg.contains("uq_custom_wf_dmn_key_version")) {
            body = "Version number already in use";
        } else {
            body = "The change conflicts with an existing record";
        }
        log.warn("Data integrity violation: {}", msg);
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", body));
    }
}

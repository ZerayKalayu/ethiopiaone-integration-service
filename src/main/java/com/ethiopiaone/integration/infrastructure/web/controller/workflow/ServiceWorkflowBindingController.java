package com.ethiopiaone.integration.infrastructure.web.controller.workflow;

import com.ethiopiaone.integration.application.service.workflow.WorkflowBindingService;
import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.ServiceWorkflowBindingRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Admin endpoints for binding a citizen service to its BPMN process.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/workflows/bindings")
@RequiredArgsConstructor
public class ServiceWorkflowBindingController {

    private final WorkflowBindingService bindingService;

    @PostMapping
    public ResponseEntity<ServiceWorkflowBinding> bind(
            @Valid @RequestBody ServiceWorkflowBindingRequest request
    ) {
        log.info("Binding service '{}' ({} / {}) to process '{}'",
                request.serviceId(), request.serviceName(),
                request.serviceCategory(), request.bpmnProcessId());

        ServiceWorkflowBinding binding = bindingService.bind(
                request.serviceId(),
                request.serviceName(),
                request.serviceCategory(),
                request.bpmnProcessId()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(binding);
    }

    @GetMapping
    public ResponseEntity<List<ServiceWorkflowBinding>> list() {
        return ResponseEntity.ok(bindingService.listAll());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        bindingService.delete(id);
        return ResponseEntity.noContent().build();
    }
}

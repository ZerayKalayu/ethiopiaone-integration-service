package com.ethiopiaone.integration.infrastructure.web.controller.workflow;

import com.ethiopiaone.integration.application.service.workflow.AdminAuditService;
import com.ethiopiaone.integration.application.service.workflow.ProcessDefinitionMetadataService;
import com.ethiopiaone.integration.application.service.workflow.WorkflowBindingService;
import com.ethiopiaone.integration.infrastructure.persistence.entity.ProcessDefinitionMetadataJpaEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/processes")
@RequiredArgsConstructor
public class ProcessDeploymentController {

    private final ProcessDefinitionMetadataService metadataService;
    private final WorkflowBindingService bindingService;
    private final AdminAuditService auditService;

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

}

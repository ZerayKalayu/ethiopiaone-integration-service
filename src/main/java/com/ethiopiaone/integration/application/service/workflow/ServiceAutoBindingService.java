package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.ServiceWorkflowBindingRepository;
import com.ethiopiaone.integration.domain.model.EngineProcessDefinition;
import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Creates the {@code service_workflow_binding} that makes a Camunda process
 * invokable through the citizen-application path.
 *
 * <p>Shared by two flows so both behave identically:
 * <ul>
 *   <li><b>deploy</b> ({@link WorkflowEngineService}): the BPMN we author or that a
 *       client deploys through the app is bound right away.</li>
 *   <li><b>capture</b> ({@link ProcessDefinitionCaptureService}): externally-deployed
 *       engine definitions are reconciled into the mirror and bound.</li>
 * </ul>
 *
 * <p>Binding is idempotent per derived service category: if a binding already
 * exists for that category it is left untouched. The derived category is a
 * best-effort friendly name from the {@code bpmnProcessId}; an admin can remap
 * it later without losing the captured definition or binding.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceAutoBindingService {

    private final ServiceWorkflowBindingRepository bindingRepository;
    private final DefinitionSyncProperties syncProperties;

    /**
     * Creates a binding for the given process unless one already exists for the
     * derived service category. Short-circuits when auto-bind is disabled.
     */
    public void autoBind(String bpmnProcessId, Long processDefinitionKey) {
        if (!syncProperties.isAutoBind()) {
            log.info("Auto-bind disabled; skipping binding for '{}'", bpmnProcessId);
            return;
        }
        String category = deriveServiceCategory(bpmnProcessId);
        Optional<ServiceWorkflowBinding> existing = bindingRepository.findByServiceCategory(category);
        if (existing.isPresent()) {
            return;
        }
        bindingRepository.save(ServiceWorkflowBinding.builder()
                .serviceId(UUID.nameUUIDFromBytes(
                        ("service-category:" + category).getBytes(StandardCharsets.UTF_8)))
                .serviceName(category)
                .serviceCategory(category)
                .bpmnProcessId(bpmnProcessId)
                .processDefinitionKey(processDefinitionKey)
                .active(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build());
        log.info("Auto-bound process '{}' to service category '{}'", bpmnProcessId, category);
    }

    /**
     * Convenience overload delegating to {@link #autoBind(String, Long)}.
     */
    void autoBind(EngineProcessDefinition engineDef) {
        autoBind(engineDef.bpmnProcessId(), engineDef.processDefinitionKey());
    }

    /**
     * Derives a display service category from a bpmnProcessId, e.g.
     * {@code process-passport-application} -> {@code Passport Application}.
     * Strips a leading {@code process-} or trailing {@code -new} convention.
     */
    String deriveServiceCategory(String bpmnProcessId) {
        if (bpmnProcessId == null || bpmnProcessId.isBlank()) {
            return "Unknown Service";
        }
        String cleaned = bpmnProcessId;
        if (cleaned.toLowerCase().startsWith("process-")) {
            cleaned = cleaned.substring("process-".length());
        }
        if (cleaned.toLowerCase().endsWith("-new")) {
            cleaned = cleaned.substring(0, cleaned.length() - "-new".length());
        }
        StringBuilder sb = new StringBuilder();
        boolean capitalize = true;
        for (char c : cleaned.toCharArray()) {
            if (c == '-' || c == '_') {
                sb.append(' ');
                capitalize = true;
            } else if (capitalize) {
                sb.append(Character.toUpperCase(c));
                capitalize = false;
            } else {
                sb.append(c);
            }
        }
        String result = sb.toString().trim();
        return result.isEmpty() ? bpmnProcessId : result;
    }
}

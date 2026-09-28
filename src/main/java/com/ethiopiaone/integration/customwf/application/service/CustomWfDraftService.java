package com.ethiopiaone.integration.customwf.application.service;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDraftRepository;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDefinition;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDraft;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * CRUD over modeler drafts plus the promote-to-definition ("Deploy") step.
 *
 * Drafts are deliberately NOT validated on save: the modeler must be able to
 * persist an incomplete canvas. Validation happens only on deploy, where
 * {@link CustomWorkflowEngineService#deploy} parses the BPMN and raises a
 * {@link CustomWorkflowException} if it is not executable.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomWfDraftService {

    private final CustomWfDraftRepository draftRepository;
    private final CustomWorkflowEngineService engine;

    @Transactional(readOnly = true)
    public List<CustomWfDraft> list() {
        return draftRepository.findAll().stream()
                .sorted(Comparator.comparing(CustomWfDraft::updatedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())).reversed())
                .toList();
    }

    @Transactional(readOnly = true)
    public CustomWfDraft get(Long id) {
        return draftRepository.findById(id)
                .orElseThrow(() -> new CustomWorkflowException("Draft not found: " + id));
    }

    @Transactional
    public CustomWfDraft create(String definitionKey, String name, String bpmnXml) {
        if (bpmnXml == null || bpmnXml.isBlank()) {
            throw new CustomWorkflowException("bpmnXml (BPMN XML string) is required");
        }
        if (definitionKey == null || definitionKey.isBlank()) {
            throw new CustomWorkflowException("definitionKey is required");
        }
        LocalDateTime now = LocalDateTime.now();
        CustomWfDraft draft = new CustomWfDraft(null, definitionKey, name, bpmnXml,
                null, null, now, now);
        return draftRepository.save(draft);
    }

    @Transactional
    public CustomWfDraft update(Long id, String name, String bpmnXml) {
        CustomWfDraft existing = get(id);
        return draftRepository.save(existing.withContent(name, bpmnXml, LocalDateTime.now()));
    }

    @Transactional
    public void delete(Long id) {
        CustomWfDraft existing = get(id);
        draftRepository.deleteById(existing.id());
    }

    /**
     * Promote a draft to a new immutable definition version and remember the
     * resulting definition on the draft. Returns the <em>updated draft</em> so
     * the caller gets the new deployed pointer/version in the same round-trip.
     */
    @Transactional
    public CustomWfDraft deploy(Long id) {
        CustomWfDraft draft = get(id);
        CustomWfDefinition definition = engine.deploy(draft.definitionKey(), draft.name(), draft.bpmnXml());
        CustomWfDraft updated = draftRepository.save(
                draft.withDeployed(definition.id(), definition.version(), LocalDateTime.now()));
        log.info("Deployed draft {} as '{}' version {}", id, definition.definitionKey(), definition.version());
        return updated;
    }
}

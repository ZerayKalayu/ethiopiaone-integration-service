package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.model.CustomWfDraft;

import java.util.List;
import java.util.Optional;

/**
 * Persistence port for modeler drafts (editable BPMN documents).
 */
public interface CustomWfDraftRepository {

    CustomWfDraft save(CustomWfDraft draft);

    Optional<CustomWfDraft> findById(Long id);

    /**
     * Every draft of a process, most recently updated first. A process key may
     * legitimately own several drafts (a scratch copy, a duplicate), so callers
     * that address a process rather than a file take {@code get(0)}.
     */
    List<CustomWfDraft> findByDefinitionKeyOrderByUpdatedAtDesc(String definitionKey);

    List<CustomWfDraft> findAll();

    void deleteById(Long id);
}

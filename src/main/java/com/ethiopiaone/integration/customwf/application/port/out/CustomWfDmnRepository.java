package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.model.CustomWfDmn;

import java.util.List;
import java.util.Optional;

/**
 * Persistence port for the custom engine's DMN store. A BPMN node names a
 * decision id, so {@link #findLatestActiveByDecisionId(String)} — not a lookup
 * by {@code dmnKey} — is the read the {@code decision-eval} topic actually needs.
 */
public interface CustomWfDmnRepository {

    CustomWfDmn save(CustomWfDmn dmn);

    Optional<CustomWfDmn> findById(Long id);

    List<CustomWfDmn> findAll();

    List<CustomWfDmn> findByDmnKey(String dmnKey);

/**
     * The graph a decision id resolves to: the active graph with the
     * highest {@code deployedAt} that declares it. Newest deployment wins, so
     * re-deploying an edited table takes effect for instances started
     * afterwards while already-running instances keep their history intact.
     */
    Optional<CustomWfDmn> findLatestActiveByDecisionId(String decisionId);

    Optional<CustomWfDmn> findByDmnKeyAndStatus(String dmnKey, String status);

    List<CustomWfDmn> lockByDmnKey(String dmnKey);

    void flush();
}

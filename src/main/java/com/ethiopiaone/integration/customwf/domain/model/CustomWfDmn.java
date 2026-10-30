package com.ethiopiaone.integration.customwf.domain.model;

import java.time.LocalDateTime;
import java.util.List;

/**
 * A deployed DMN decision requirements graph for the custom engine — the
 * counterpart of {@link CustomWfDefinition} for decisions. One row is one
 * version of one {@code <definitions>} document; the raw {@code dmnXml} is kept
 * so the graph can always be re-parsed and rendered.
 *
 * <p>{@code decisionIds} is denormalised at deploy time from the parsed graph.
 * A {@code <businessRuleTask>} references a <em>decision id</em> (via
 * {@code <ethio:calledDecision decisionId="..."/>}), not a graph, so this is
 * the list the engine resolves a decision id against.
 */
public record CustomWfDmn(
        Long id,
        String dmnKey,
        String name,
        String namespace,
        Integer version,
        String dmnXml,
        List<String> decisionIds,
        String status,
        boolean active,
        LocalDateTime deployedAt
) {

    public CustomWfDmn {
        if (dmnKey == null || dmnKey.isBlank()) {
            throw new IllegalArgumentException("dmnKey is required");
        }
        decisionIds = decisionIds == null ? List.of() : List.copyOf(decisionIds);
        name = name == null || name.isBlank() ? dmnKey : name.trim();
    }

    public boolean holdsDecision(String decisionId) {
        return decisionId != null && decisionIds.contains(decisionId);
    }
}

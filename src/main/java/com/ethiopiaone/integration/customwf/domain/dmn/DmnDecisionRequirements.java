package com.ethiopiaone.integration.customwf.domain.dmn;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A parsed DMN {@code <definitions>} document: the decision requirements graph.
 * Decisions are indexed by id so {@code requiredDecision} references can be
 * resolved during evaluation.
 */
public record DmnDecisionRequirements(String id,
                                      String name,
                                      String namespace,
                                      List<DmnDecision> decisions) {

    public DmnDecisionRequirements {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("DMN definitions have no id");
        }
        if (decisions == null || decisions.isEmpty()) {
            throw new IllegalArgumentException(
                    "DMN definitions '" + id + "' contain no decision");
        }
        decisions = List.copyOf(decisions);
        name = name == null || name.isBlank() ? id : name.trim();
    }

    public Optional<DmnDecision> decision(String decisionId) {
        return decisions.stream().filter(d -> d.id().equals(decisionId)).findFirst();
    }

    public DmnDecision requireDecision(String decisionId) {
        return decision(decisionId).orElseThrow(() -> new DmnEvaluationException(
                "DMN graph '" + id + "' has no decision '" + decisionId + "'"));
    }

    public Map<String, DmnDecision> byId() {
        Map<String, DmnDecision> index = new LinkedHashMap<>();
        decisions.forEach(d -> index.put(d.id(), d));
        return index;
    }
}

package com.ethiopiaone.integration.customwf.domain.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable in-memory representation of a deployed process definition,
 * produced by the BPMN parser and cached on the definition entity.
 */
public final class CustomWfProcessModel {

    private final String definitionKey;
    private final String processId;
    private final String processName;
    private final Map<String, CustomWfFlowNode> nodesById;
    private final Map<String, CustomWfSequenceFlow> flowsById;
    private final String startElementId;

    public CustomWfProcessModel(
            String definitionKey,
            String processId,
            String processName,
            List<CustomWfFlowNode> nodes,
            List<CustomWfSequenceFlow> flows,
            String startElementId
    ) {
        this.definitionKey = definitionKey;
        this.processId = processId;
        this.processName = processName;
        this.startElementId = startElementId;

        Map<String, CustomWfFlowNode> n = new LinkedHashMap<>();
        nodes.forEach(node -> n.put(node.id(), node));
        this.nodesById = Map.copyOf(n);

        Map<String, CustomWfSequenceFlow> f = new LinkedHashMap<>();
        flows.forEach(flow -> f.put(flow.id(), flow));
        this.flowsById = Map.copyOf(f);
    }

    public String definitionKey() { return definitionKey; }

    public String processId() { return processId; }

    /** The human-readable BPMN process name ({@code <bpmn:process name="...">}). */
    public String processName() { return processName; }

    public String startElementId() { return startElementId; }

    public Map<String, CustomWfFlowNode> nodes() { return nodesById; }

    public Map<String, CustomWfSequenceFlow> flows() { return flowsById; }

    public Optional<CustomWfFlowNode> node(String elementId) {
        return Optional.ofNullable(nodesById.get(elementId));
    }

    public Optional<CustomWfSequenceFlow> flow(String flowId) {
        return Optional.ofNullable(flowsById.get(flowId));
    }
}
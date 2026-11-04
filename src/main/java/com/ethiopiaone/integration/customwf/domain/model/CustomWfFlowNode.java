package com.ethiopiaone.integration.customwf.domain.model;

import com.ethiopiaone.integration.customwf.domain.enums.CustomWfElementType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A single flow node in a parsed process definition: a task, event or gateway.
 * Holds both the element attributes and its incident sequence flows.
 */
public record CustomWfFlowNode(
        String id,
        String name,
        CustomWfElementType type,
        String taskTopic,
        String candidateGroups,
        String formId,
        String formKey,
        List<String> incomingFlowIds,
        List<String> outgoingFlowIds,
        Map<String, String> customHeaders,
        String defaultFlowId
) {

    public CustomWfFlowNode(String id, String name, CustomWfElementType type, String taskTopic, String candidateGroups, String formId, String formKey, List<String> incomingFlowIds, List<String> outgoingFlowIds, Map<String, String> customHeaders) {
        this(id, name, type, taskTopic, candidateGroups, formId, formKey, incomingFlowIds, outgoingFlowIds, customHeaders, null);
    }

    public CustomWfFlowNode {
        incomingFlowIds = List.copyOf(incomingFlowIds);
        outgoingFlowIds = List.copyOf(outgoingFlowIds);
        customHeaders = customHeaders == null ? Map.of() : Map.copyOf(customHeaders);
    }
}
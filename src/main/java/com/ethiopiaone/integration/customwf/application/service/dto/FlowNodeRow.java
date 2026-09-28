package com.ethiopiaone.integration.customwf.application.service.dto;

/**
 * A selectable flow node of a process definition, used by the Operate-style
 * "Flow Node" filter criterion.
 */
public record FlowNodeRow(
        String id,
        String name,
        String type,
        String candidateGroups
) {
}

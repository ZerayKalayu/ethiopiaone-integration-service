package com.ethiopiaone.integration.customwf.domain.model;

import java.util.List;

/**
 * A directed sequence flow between two flow nodes. Carries the optional
 * condition expression and the exclusive-gateway default flow marker.
 * The custom engine evaluates {@code condition} only when the source node
 * is an exclusive gateway; the first matching flow is taken (or the default).
 */
public record CustomWfSequenceFlow(
        String id,
        String sourceElementId,
        String targetElementId,
        String condition,
        boolean defaultFlow
) {}
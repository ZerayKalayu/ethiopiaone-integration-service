package com.ethiopiaone.integration.customwf.domain.model;

import com.ethiopiaone.integration.customwf.domain.enums.WfPackageStatus;

import java.time.LocalDateTime;

/**
 * A workflow package version: the BPMN+DMN bundle that a service is routed to
 * (V40). The package owns the version state ({@code DRAFT}/{@code PUBLISHED}/
 * {@code RETIRED}) that {@link CustomWfDefinition} alone does not carry, and it
 * pins the DMN set an instance evaluates against for its whole life.
 *
 * <p>{@code definitionId} points at the deployed {@link CustomWfDefinition}
 * (this engine's BPMN version) and {@code publishedAt} is set when the version
 * first goes live, staying set after it is retired.</p>
 */
public record WfPackage(
        Long id,
        String packageKey,
        String name,
        Integer version,
        WfPackageStatus status,
        Long definitionId,
        LocalDateTime publishedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public boolean isPublished() {
        return status == WfPackageStatus.PUBLISHED;
    }
}

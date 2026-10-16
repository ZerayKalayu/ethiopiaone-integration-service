package com.ethiopiaone.integration.customwf.domain.model;

import com.ethiopiaone.integration.customwf.domain.enums.WfPackageStatus;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A workflow package version: the BPMN+DMN bundle that a service is routed to
 * (V40). The package owns the version state ({@code DRAFT}/{@code PUBLISHED}/
 * {@code RETIRED}) that {@link CustomWfDefinition} alone does not carry, and it
 * pins the DMN set an instance evaluates against for its whole life.
 *
 * <p>{@code definitionId} points at the deployed {@link CustomWfDefinition}
 * (this engine's BPMN version) and {@code publishedAt} is set when the version
 * first goes live, staying set after it is retired.</p>
 *
 * <p>{@code serviceCatalogId} (V47) is the one catalog service this workflow
 * routes: the database holds at most one non-RETIRED package per service, so a
 * service with an active workflow cannot have a second one authored. It is
 * {@code null} on packages created before service-bound authoring.</p>
 *
 * <p>{@code lockVersion} (V47) is the optimistic-lock counter for the in-place
 * DRAFT update. It is separate from {@code version} (the business version)
 * because a DRAFT's business version does not change while the author saves,
 * so it cannot carry a conflict signal. A save that supplies a stale
 * {@code lockVersion} is rejected rather than silently overwriting another
 * author's work.</p>
 */
public record WfPackage(
        Long id,
        String packageKey,
        String name,
        Integer version,
        WfPackageStatus status,
        Long definitionId,
        UUID serviceCatalogId,
        LocalDateTime publishedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        long lockVersion
) {

    public boolean isPublished() {
        return status == WfPackageStatus.PUBLISHED;
    }

    public boolean isDraft() {
        return status == WfPackageStatus.DRAFT;
    }

    /** A copy with the same identity but a new optimistic-lock counter. */
    public WfPackage withLockVersion(long newLockVersion) {
        return new WfPackage(id, packageKey, name, version, status, definitionId, serviceCatalogId,
                publishedAt, createdAt, updatedAt, newLockVersion);
    }
}

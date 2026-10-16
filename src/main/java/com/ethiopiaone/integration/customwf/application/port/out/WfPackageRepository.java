package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.model.WfPackage;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence port for workflow packages (the versioned BPMN+DMN bundle a
 * service is routed to).
 */
public interface WfPackageRepository {

    WfPackage save(WfPackage pkg);

    /**
     * Pushes pending writes to the database without ending the transaction.
     *
     * <p>Needed only where two writes to the same {@code package_key} must reach
     * the database in a defined order against the partial unique index
     * {@code uq_wf_package_published}: Hibernate defers every update to the
     * pre-commit flush and issues them in an order of its own choosing, so the
     * row that is retired and the row that takes its place can otherwise land
     * the other way round and collide.</p>
     */
    void flush();

    Optional<WfPackage> findById(Long id);

    /**
     * The single live version of a package key, if any. Empty while the key has
     * only drafts (or its only live version has been retired). The database
     * enforces at most one published row per key, so this returns at most one.
     */
    Optional<WfPackage> findPublishedByKey(String packageKey);

    /** One exact version of a package key; the (key, version) pair is unique. */
    Optional<WfPackage> findByKeyAndVersion(String packageKey, Integer version);

    /**
     * The newest non-RETIRED (DRAFT or PUBLISHED) package bound to a catalog
     * service, if any (V47). Empty while the service has no workflow or its only
     * workflow has been retired.
     *
     * <p>Since V48 a service may hold <em>one</em> DRAFT <em>and</em> one
     * PUBLISHED row at once (the next version is authored alongside the live
     * one); this returns whichever has the higher business version, which is
     * the in-progress draft when there is one.</p>
     */
    Optional<WfPackage> findActiveByServiceCatalogId(UUID serviceCatalogId);

    /** Every DRAFT or PUBLISHED package — the services that already have a workflow. */
    List<WfPackage> listActive();

    List<WfPackage> list();
}

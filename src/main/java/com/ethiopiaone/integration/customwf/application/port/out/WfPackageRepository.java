package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.model.WfPackage;

import java.util.List;
import java.util.Optional;

/**
 * Persistence port for workflow packages (the versioned BPMN+DMN bundle a
 * service is routed to).
 */
public interface WfPackageRepository {

    WfPackage save(WfPackage pkg);

    Optional<WfPackage> findById(Long id);

    /**
     * The single live version of a package key, if any. Empty while the key has
     * only drafts (or its only live version has been retired). The database
     * enforces at most one published row per key, so this returns at most one.
     */
    Optional<WfPackage> findPublishedByKey(String packageKey);

    /** One exact version of a package key; the (key, version) pair is unique. */
    Optional<WfPackage> findByKeyAndVersion(String packageKey, Integer version);

    List<WfPackage> list();
}

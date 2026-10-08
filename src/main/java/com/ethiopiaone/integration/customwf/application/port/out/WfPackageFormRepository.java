package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.model.WfPackageForm;

import java.util.List;

/**
 * Persistence port for the {@code wf_package_form} join (V45): which
 * {@code form_definition} rows a package claims.
 *
 * <p>Mirrors {@link WfPackageDmnRepository} one-for-one — same three
 * operations, same "the membership set belongs to a draft until publish pins
 * it" rule.</p>
 */
public interface WfPackageFormRepository {

    /** The package's form set, ordered by form id so the descriptor is stable. */
    List<WfPackageForm> findByPackage(Long packageId);

    List<WfPackageForm> saveAll(List<WfPackageForm> links);

    /**
     * Drops the whole membership set. Used when a draft's form bundle is
     * re-declared; a published package's set is pinned by its instances and is
     * never cleared.
     */
    void deleteByPackage(Long packageId);
}

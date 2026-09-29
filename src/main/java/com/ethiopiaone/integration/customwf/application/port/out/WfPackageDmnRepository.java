package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.model.WfPackageDmn;

import java.util.List;

/**
 * Persistence port for the {@code wf_package_dmn} join (V40): which
 * {@code custom_wf_dmn} graphs a package claims.
 *
 * <p>This is what makes A3 expressible. A decision id a BPMN names has to
 * resolve inside the package the instance started with, and the set of graphs
 * that may satisfy it is exactly the rows this port returns.</p>
 */
public interface WfPackageDmnRepository {

    /** The package's DMN set, ordered by DMN id so the descriptor is stable. */
    List<WfPackageDmn> findByPackage(Long packageId);

    List<WfPackageDmn> saveAll(List<WfPackageDmn> links);

    /**
     * Drops the whole membership set. Used when a draft's DMN bundle is
     * re-declared; a published package's set is pinned by its instances and is
     * never cleared.
     */
    void deleteByPackage(Long packageId);
}

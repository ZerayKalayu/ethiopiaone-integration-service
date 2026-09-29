package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.model.WfDmnInputBinding;

import java.util.List;

/**
 * Persistence port for the DMN input bindings of a package. Bindings are read
 * per package, so they follow the instance's package rather than the newest
 * global graph.
 */
public interface WfDmnInputBindingRepository {

    List<WfDmnInputBinding> findByPackage(Long packageId);

    List<WfDmnInputBinding> saveAll(List<WfDmnInputBinding> bindings);

    /**
     * Drops every binding of a package, so the bindings endpoint can be
     * <em>replace</em> rather than append. Without it a binding the caller
     * removed would keep satisfying validation, and the package would publish
     * against a DMN input that no longer has a declared source.
     */
    void deleteByPackage(Long packageId);
}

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
}

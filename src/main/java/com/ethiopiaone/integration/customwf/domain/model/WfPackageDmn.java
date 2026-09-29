package com.ethiopiaone.integration.customwf.domain.model;

/**
 * One membership of the {@code wf_package_dmn} join table: the package claims
 * the DMN graph with this id. The relation is genuinely N:M (a DMN may serve
 * several packages) so the join is modelled as its own row rather than a column
 * on {@link WfPackage}.
 */
public record WfPackageDmn(
        Long packageId,
        Long dmnId
) {
}

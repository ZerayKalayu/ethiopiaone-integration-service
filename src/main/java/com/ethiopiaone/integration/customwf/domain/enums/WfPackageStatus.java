package com.ethiopiaone.integration.customwf.domain.enums;

/**
 * Lifecycle of a workflow package version. {@code DRAFT} is never-published,
 * {@code PUBLISHED} is the current live version and {@code RETIRED} is a
 * superseded version that is kept so its history (and {@code published_at})
 * survives. Mirrors the {@code chk_wf_package_status} CHECK (V40).
 */
public enum WfPackageStatus {
    DRAFT,
    PUBLISHED,
    RETIRED
}

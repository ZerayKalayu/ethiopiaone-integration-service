package com.ethiopiaone.integration.customwf.domain.enums;

/**
 * Lifecycle of a service form definition version. Matches
 * {@link WfPackageStatus} deliberately: {@code DRAFT} is never-published,
 * {@code PUBLISHED} is the single live form per {@code (service, type)} and
 * {@code RETIRED} is a superseded version kept for history. Mirrors the
 * {@code chk_form_definition_status} CHECK (V40).
 */
public enum FormDefinitionStatus {
    DRAFT,
    PUBLISHED,
    RETIRED
}

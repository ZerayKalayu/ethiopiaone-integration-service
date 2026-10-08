package com.ethiopiaone.integration.customwf.domain.model;

/**
 * One membership of the {@code wf_package_form} join table (V45): the package
 * claims the form definition with this id. The relation is N:M — the same
 * intake form may serve several processes — so the join is modelled as its own
 * row, exactly as {@link WfPackageDmn} is for DMN graphs.
 *
 * <p>Membership is what lets publish promote a package's DRAFT forms to
 * PUBLISHED in one transaction, retiring the incumbent of each form's
 * {@code (service_id, service_type)} pair along the way.</p>
 */
public record WfPackageForm(
        Long packageId,
        Long formId
) {
}

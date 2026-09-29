package com.ethiopiaone.integration.customwf.domain.exception;

import com.ethiopiaone.integration.customwf.domain.model.ValidationReport;

/**
 * Raised by the publish gate when a package still has validation errors. The
 * whole {@link ValidationReport} rides along, so the 4xx body can return the
 * findings rather than a sentence that has to be re-derived by the caller.
 *
 * <p>Thrown before any write, which is what makes "publishing a package with
 * errors does not change its status" true by construction rather than by
 * careful ordering inside the transaction.</p>
 */
public class PackageValidationFailedException extends RuntimeException {

    private final transient ValidationReport report;

    public PackageValidationFailedException(Long packageId, ValidationReport report) {
        super("Package " + packageId + " cannot be published: "
                + report.errors().size() + " validation error(s) — "
                + report.errors().stream().map(ValidationReport.Finding::subject).distinct().toList());
        this.report = report;
    }

    public ValidationReport getReport() {
        return report;
    }
}

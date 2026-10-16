package com.ethiopiaone.integration.customwf.domain.exception;

/**
 * Raised when an in-place DRAFT save supplies a stale optimistic-lock version:
 * someone else saved the same draft since this editor loaded it. Mapped to
 * HTTP 409 by {@code WfPackageController} so the modeler can tell the author
 * their copy is behind rather than silently overwriting the other save.
 */
public class PackageLockConflictException extends CustomWorkflowException {

    private final Long packageId;
    private final long expectedLockVersion;
    private final long actualLockVersion;

    public PackageLockConflictException(Long packageId, long expectedLockVersion, long actualLockVersion) {
        super("Package " + packageId + " was modified by someone else (your lock version "
                + expectedLockVersion + ", current " + actualLockVersion + "); reload it before saving");
        this.packageId = packageId;
        this.expectedLockVersion = expectedLockVersion;
        this.actualLockVersion = actualLockVersion;
    }

    public Long getPackageId() {
        return packageId;
    }

    public long getExpectedLockVersion() {
        return expectedLockVersion;
    }

    public long getActualLockVersion() {
        return actualLockVersion;
    }
}

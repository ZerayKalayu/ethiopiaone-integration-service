package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

/**
 * The editable parts of a user's identity. A user is stored as one row per
 * workflow role and every one of those rows carries the same display name and
 * email, so an edit applies to all of them.
 */
public record UpdateUserProfileRequest(
        String displayName,

        String email
) {
}

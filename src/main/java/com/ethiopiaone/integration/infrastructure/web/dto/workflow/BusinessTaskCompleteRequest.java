package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import java.util.Map;

/**
 * Request body for completing a business user task.
 *
 * <p>{@code decision} is an optional officer decision used to disambiguate
 * returns: {@code "RETURN_FOR_CORRECTION"} sends the application back to the
 * citizen (recording the {@code correctionReason}); {@code "REJECT"} is a
 * terminal rejection; {@code "APPROVE"} (the default) forwards it.
 */
public record BusinessTaskCompleteRequest(
        Map<String, Object> variables,
        String changedBy,
        String comment,
        String decision,
        String correctionReason
) {
}

package com.ethiopiaone.integration.domain.model;

import java.time.LocalDateTime;
import java.util.UUID;

public record ApplicationComment(
        UUID id,
        UUID applicationId,
        UUID taskId,
        String authorId,
        String authorRole,
        Visibility visibility,
        Type type,
        String body,
        LocalDateTime createdAt
) {
    public enum Visibility {
        INTERNAL,
        CITIZEN_VISIBLE
    }

    public enum Type {
        COMMENT,
        INFO_REQUEST,
        CITIZEN_RESPONSE,
        SYSTEM
    }
}

package com.ethiopiaone.integration.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record InfoRequest(
        UUID id,
        UUID applicationId,
        UUID taskId,
        String requestedBy,
        Status status,
        LocalDateTime dueDate,
        LocalDateTime createdAt,
        LocalDateTime fulfilledAt
) {
    public enum Status {
        OPEN,
        FULFILLED,
        CANCELLED
    }
}

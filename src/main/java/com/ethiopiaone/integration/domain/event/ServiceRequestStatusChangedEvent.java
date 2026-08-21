// domain/event/ServiceRequestStatusChangedEvent.java
package com.ethiopiaone.integration.domain.event;

import com.ethiopiaone.integration.domain.enums.RequestStatus;
import java.time.LocalDateTime;
import java.util.UUID;

public record ServiceRequestStatusChangedEvent(
        UUID requestId,
        String referenceNumber,
        RequestStatus fromStatus,
        RequestStatus toStatus,
        String changedAt,
        String note
) {}
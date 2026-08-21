// domain/event/ServiceRequestSubmittedEvent.java
package com.ethiopiaone.integration.domain.event;

import java.time.LocalDateTime;
import java.util.UUID;

public record ServiceRequestSubmittedEvent(
        UUID requestId,
        UUID citizenId,
        UUID serviceId,
        String referenceNumber,
        LocalDateTime submittedAt
) {}
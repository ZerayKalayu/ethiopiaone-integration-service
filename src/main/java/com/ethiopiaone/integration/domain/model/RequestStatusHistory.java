// domain/model/RequestStatusHistory.java
package com.ethiopiaone.integration.domain.model;

import com.ethiopiaone.integration.domain.enums.RequestStatus;
import lombok.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequestStatusHistory {

    private UUID id;
    private UUID serviceRequestId;
    private RequestStatus fromStatus;    // null for initial SUBMITTED entry
    private RequestStatus toStatus;
    private String changedBy;            // Keycloak userId or "SYSTEM"
    private String note;
    private LocalDateTime changedAt;

    public static RequestStatusHistory record(
            UUID serviceRequestId,
            RequestStatus fromStatus,
            RequestStatus toStatus,
            String changedBy,
            String note
    ) {
        return RequestStatusHistory.builder()
                .id(UUID.randomUUID())
                .serviceRequestId(serviceRequestId)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .changedBy(changedBy)
                .note(note)
                .changedAt(LocalDateTime.now())
                .build();
    }
}
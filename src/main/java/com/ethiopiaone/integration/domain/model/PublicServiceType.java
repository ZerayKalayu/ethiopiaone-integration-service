package com.ethiopiaone.integration.domain.model;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicServiceType {

    private UUID id;
    private UUID serviceId;
    private String typeCode;
    private String displayName;
    private BigDecimal cost;
    private Integer processingDays;
    private boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

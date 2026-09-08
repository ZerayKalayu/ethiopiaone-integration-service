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
public class PublicService {

    private UUID id;
    private UUID categoryId;
    private UUID orgId;
    private String code;
    private String name;
    private String description;
    private String status;
    private String bpmnProcessId;
    private BigDecimal defaultCost;
    private Integer defaultProcessingDays;
    private boolean requiresDocuments;
    private boolean online;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

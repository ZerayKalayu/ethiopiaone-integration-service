package com.ethiopiaone.integration.infrastructure.persistence.entity;

import com.ethiopiaone.integration.domain.model.InfoRequestItem;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "info_request_item")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfoRequestItemEntity {
    @Id
    private UUID id;

    @Column(name = "info_request_id", nullable = false)
    private UUID infoRequestId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InfoRequestItem.Kind kind;

    @Column(nullable = false)
    private String label;

    @Column(name = "document_type_code")
    private String documentTypeCode;

    @Column(precision = 19, scale = 2)
    private BigDecimal amount;

    private String currency;

    @Column(nullable = false)
    private boolean required;

    @Column(nullable = false)
    private boolean fulfilled;
}

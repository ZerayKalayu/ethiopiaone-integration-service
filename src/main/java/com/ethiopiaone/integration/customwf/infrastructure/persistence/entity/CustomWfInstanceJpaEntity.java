package com.ethiopiaone.integration.customwf.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;

@Entity
@Table(
        name = "custom_wf_instance",
        indexes = {
                @Index(name = "idx_custom_wf_instance_status", columnList = "status"),
                @Index(name = "idx_custom_wf_instance_package", columnList = "package_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomWfInstanceJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(name = "instance_key", nullable = false, length = 64)
    private String instanceKey;

    @Column(name = "definition_id", nullable = false)
    private Long definitionId;

    @Column(name = "definition_key", nullable = false, length = 255)
    private String definitionKey;

    @Column(name = "definition_version", nullable = false)
    private Integer definitionVersion;

    @Column(name = "package_id")
    private Long packageId;

    @Column(name = "business_key", length = 255)
    private String businessKey;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "variables", nullable = false)
    private Map<String, Object> variables;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    @Column(name = "incident_element_id", length = 255)
    private String incidentElementId;

    @Column(name = "incident_message")
    private String incidentMessage;
}
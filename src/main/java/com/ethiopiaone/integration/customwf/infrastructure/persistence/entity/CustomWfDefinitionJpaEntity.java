package com.ethiopiaone.integration.customwf.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "custom_wf_definition",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_custom_wf_definition",
                columnNames = {"definition_key", "version"}
        ),
        indexes = @Index(name = "idx_custom_wf_definition_key", columnList = "definition_key, active")
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomWfDefinitionJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(name = "definition_key", nullable = false, length = 255)
    private String definitionKey;

    @Column(name = "name", length = 255)
    private String name;

    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "bpmn_xml", nullable = false)
    private String bpmnXml;

    @Column(name = "active", nullable = false)
    private Boolean active;

    @Column(name = "deployed_at", nullable = false)
    private LocalDateTime deployedAt;
}
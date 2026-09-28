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

import java.time.LocalDateTime;

@Entity
@Table(
        name = "custom_wf_draft",
        indexes = {
                @Index(name = "idx_custom_wf_draft_definition_key", columnList = "definition_key"),
                @Index(name = "idx_custom_wf_draft_updated_at", columnList = "updated_at")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomWfDraftJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(name = "definition_key", nullable = false, length = 255)
    private String definitionKey;

    @Column(name = "name", length = 255)
    private String name;

    @Column(name = "bpmn_xml", nullable = false)
    private String bpmnXml;

    @Column(name = "deployed_definition_id")
    private Long deployedDefinitionId;

    @Column(name = "deployed_version")
    private Integer deployedVersion;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

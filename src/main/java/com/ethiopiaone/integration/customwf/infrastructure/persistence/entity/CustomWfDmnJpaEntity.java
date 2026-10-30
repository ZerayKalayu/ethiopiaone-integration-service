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
import java.util.List;

@Entity
@Table(
        name = "custom_wf_dmn",
        indexes = {
                @Index(name = "idx_custom_wf_dmn_dmn_key", columnList = "dmn_key"),
                @Index(name = "idx_custom_wf_dmn_deployed_at", columnList = "deployed_at")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomWfDmnJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(name = "dmn_key", nullable = false, length = 255)
    private String dmnKey;

    @Column(name = "name", length = 255)
    private String name;

    @Column(name = "namespace", length = 255)
    private String namespace;

    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "dmn_xml", nullable = false)
    private String dmnXml;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "decision_ids", nullable = false, columnDefinition = "text[]")
    private List<String> decisionIds;

    @Column(name = "status", nullable = false, length = 16)
    private String status;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "deployed_at")
    private LocalDateTime deployedAt;
}

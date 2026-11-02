package com.ethiopiaone.integration.customwf.infrastructure.persistence.entity;

import com.ethiopiaone.integration.customwf.domain.enums.FormDefinitionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
import java.util.Map;
import java.util.UUID;

/**
 * {@code form_definition} (V40). {@code fields} is a JSONB array reusing the
 * existing {@link FormFieldDefinition} shape. The partial unique index on the
 * published row and the GIN index on {@code fields} are created by the
 * migration, so only the plain btree index is declared here.
 */
@Entity
@Table(
        name = "form_definition",
        indexes = @Index(name = "idx_form_definition_service", columnList = "service_id")
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FormDefinitionJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(name = "service_id", nullable = false)
    private UUID serviceId;

    @Column(name = "service_type", length = 50)
    private String serviceType;

    /** V45: the key {@code <ethio:formDefinition formKey>} names; NULL on pre-V45 rows. */
    @Column(name = "form_key", length = 255)
    private String formKey;

    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "title", length = 255)
    private String title;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "fields", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> fields;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "variable_mapping", columnDefinition = "jsonb")
    private Map<String, String> variableMapping;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private FormDefinitionStatus status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /**
     * Explicit field order within the form schema {@code properties}.
     * Stored as a JSONB array of field key strings, preserving the
     * designer‑authored sequence. When empty the default ordering
     * is the insertion order of the {@code properties} Map.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "field_order", columnDefinition = "jsonb")
    private List<String> fieldOrder;
}

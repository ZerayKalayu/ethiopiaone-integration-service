package com.ethiopiaone.integration.customwf.infrastructure.persistence.entity;

import com.ethiopiaone.integration.customwf.domain.enums.WfDmnInputBindingSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;

/**
 * {@code wf_dmn_input_binding} (V40). {@code derived_map} and
 * {@code constant_value} are JSONB; the one-total CHECK that keeps the three
 * source shapes mutually exclusive is enforced by the migration, not here.
 */
@Entity
@Table(name = "wf_dmn_input_binding")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WfDmnInputBindingJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(name = "package_id", nullable = false)
    private Long packageId;

    @Column(name = "decision_id", nullable = false, length = 255)
    private String decisionId;

    @Column(name = "input_name", nullable = false, length = 255)
    private String inputName;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 20)
    private WfDmnInputBindingSource source;

    @Column(name = "form_field_key", length = 255)
    private String formFieldKey;

    @Column(name = "derived_from", length = 255)
    private String derivedFrom;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "derived_map", columnDefinition = "jsonb")
    private Map<String, Object> derivedMap;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "constant_value", columnDefinition = "jsonb")
    private Map<String, Object> constantValue;
}

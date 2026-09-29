package com.ethiopiaone.integration.customwf.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.Objects;

/**
 * {@code wf_package_dmn} (V40) — the package-to-DMN join table. The primary key
 * is the pair itself, so the entity carries two {@code @Id} fields with an
 * {@link IdClass} rather than a surrogate key.
 */
@Entity
@Table(
        name = "wf_package_dmn",
        indexes = @Index(name = "idx_wf_package_dmn_dmn", columnList = "dmn_id")
)
@IdClass(WfPackageDmnJpaEntity.Key.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WfPackageDmnJpaEntity {

    @Id
    @Column(name = "package_id", nullable = false)
    private Long packageId;

    @Id
    @Column(name = "dmn_id", nullable = false)
    private Long dmnId;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Key implements Serializable {

        private Long packageId;
        private Long dmnId;

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof Key other)) {
                return false;
            }
            return Objects.equals(packageId, other.packageId)
                    && Objects.equals(dmnId, other.dmnId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(packageId, dmnId);
        }
    }
}

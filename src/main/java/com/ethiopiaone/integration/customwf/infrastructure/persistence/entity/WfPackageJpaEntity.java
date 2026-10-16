package com.ethiopiaone.integration.customwf.infrastructure.persistence.entity;

import com.ethiopiaone.integration.customwf.domain.enums.WfPackageStatus;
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

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * {@code wf_package} (V40). The GIN/unique indexes and the status CHECK live in
 * the migration; only the plain columns are mapped here. The status is stored as
 * a VARCHAR, per Platform Rule 8 (no Postgres enum type).
 *
 * <p>V47 adds {@code service_catalog_id} (the one routed service) and
 * {@code lock_version} (the optimistic-lock counter); both are plain columns
 * here, and their FK / partial-unique constraints live in the migration.</p>
 */
@Entity
@Table(name = "wf_package")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WfPackageJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(name = "package_key", nullable = false, length = 255)
    private String packageKey;

    @Column(name = "name", length = 255)
    private String name;

    @Column(name = "version", nullable = false)
    private Integer version;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private WfPackageStatus status;

    @Column(name = "definition_id", nullable = false)
    private Long definitionId;

    @Column(name = "service_catalog_id")
    private UUID serviceCatalogId;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "lock_version", nullable = false)
    private long lockVersion;
}

package com.ethiopiaone.integration.customwf.infrastructure.persistence.repository;

import com.ethiopiaone.integration.customwf.domain.enums.WfPackageStatus;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.WfPackageJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WfPackageJpaRepository extends JpaRepository<WfPackageJpaEntity, Long> {

    /**
     * The live version of a package key. The database holds at most one
     * published row per key (the partial unique index), so this returns at most
     * one; the {@code top} keeps a bad-state row from raising instead of
     * picking the newest deterministically.
     */
    Optional<WfPackageJpaEntity> findTopByPackageKeyAndStatusOrderByVersionDesc(
            String packageKey, WfPackageStatus status);

    /** One exact version; the (key, version) pair is unique. */
    Optional<WfPackageJpaEntity> findByPackageKeyAndVersion(String packageKey, Integer version);

    /**
     * The non-RETIRED package for a service (V47). The partial unique index
     * {@code uq_wf_package_service_active} holds at most one, so the newest by
     * version is the only row; {@code top} keeps a bad-state row from raising.
     */
    Optional<WfPackageJpaEntity> findTopByServiceCatalogIdAndStatusInOrderByVersionDesc(
            UUID serviceCatalogId, Collection<WfPackageStatus> statuses);

    List<WfPackageJpaEntity> findByStatusIn(Collection<WfPackageStatus> statuses);
}

package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.PublicServiceTypeJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PublicServiceTypeJpaRepository extends JpaRepository<PublicServiceTypeJpaEntity, UUID> {

    List<PublicServiceTypeJpaEntity> findByServiceIdOrderByDisplayNameAsc(UUID serviceId);

    Optional<PublicServiceTypeJpaEntity> findByServiceIdAndTypeCode(UUID serviceId, String typeCode);
}

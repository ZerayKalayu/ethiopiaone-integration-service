package com.ethiopiaone.integration.customwf.infrastructure.persistence.repository;

import com.ethiopiaone.integration.customwf.domain.enums.FormDefinitionStatus;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.FormDefinitionJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface FormDefinitionJpaRepository extends JpaRepository<FormDefinitionJpaEntity, Long> {

    /** The typed form for a service — the first arm of the resolution rule. */
    Optional<FormDefinitionJpaEntity> findByServiceIdAndServiceTypeAndStatus(
            UUID serviceId, String serviceType, FormDefinitionStatus status);

    /**
     * The service-wide form — the fallback arm, used when no typed form is
     * published (the Business Registration case, a service with no sub-types).
     */
    Optional<FormDefinitionJpaEntity> findByServiceIdAndServiceTypeIsNullAndStatus(
            UUID serviceId, FormDefinitionStatus status);

    /** The published row for an authored key (V45); empty means the key does not resolve. */
    Optional<FormDefinitionJpaEntity> findByFormKeyAndStatus(String formKey, FormDefinitionStatus status);
}

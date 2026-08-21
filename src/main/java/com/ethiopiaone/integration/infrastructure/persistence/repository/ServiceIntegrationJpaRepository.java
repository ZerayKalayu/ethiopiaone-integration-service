// infrastructure/persistence/repository/ServiceIntegrationJpaRepository.java
package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.domain.enums.AuthenticationType;
import com.ethiopiaone.integration.domain.enums.IntegrationType;
import com.ethiopiaone.integration.infrastructure.persistence.entity.ServiceIntegrationJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ServiceIntegrationJpaRepository
        extends JpaRepository<ServiceIntegrationJpaEntity, UUID> {

    Optional<ServiceIntegrationJpaEntity> findById(UUID serviceId);
    Optional<ServiceIntegrationJpaEntity> findByIntegrationTypeAndBaseUrlAndDestinationPathAndClientIdAndAuthType(
            IntegrationType integrationType,
            String baseUrl,
            String destinationPath,
            String clientId,
            AuthenticationType authType
    );


    List<ServiceIntegrationJpaEntity> findByEnabled(boolean enabled);
}
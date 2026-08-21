// infrastructure/persistence/adapter/ServiceIntegrationRepositoryAdapter.java
package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.ServiceIntegrationRepository;
import com.ethiopiaone.integration.domain.enums.AuthenticationType;
import com.ethiopiaone.integration.domain.enums.IntegrationType;
import com.ethiopiaone.integration.domain.model.ServiceIntegration;
import com.ethiopiaone.integration.infrastructure.persistence.entity.ServiceIntegrationJpaEntity;
import com.ethiopiaone.integration.infrastructure.persistence.repository.ServiceIntegrationJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ServiceIntegrationRepositoryAdapter implements ServiceIntegrationRepository {

    private final ServiceIntegrationJpaRepository jpaRepository;
    private final ServiceIntegrationPersistenceMapper mapper;

    @Override
    public ServiceIntegration save(ServiceIntegration integration) {
        return mapper.toDomain(
                jpaRepository.save(mapper.toEntity(integration))
        );
    }

    @Override
    public Optional<ServiceIntegration> findById(UUID id) {
        return jpaRepository.findById(id).map(mapper::toDomain);
    }


    @Override
    public Optional<ServiceIntegration> findByIntegrationTypeAndBaseUrlAndDestinationPathAndClientIdAndAuthType(
            IntegrationType integrationType,
            String baseUrl,
            String destinationPath,
            String clientId,
            AuthenticationType authType
    ) {
        return jpaRepository.findByIntegrationTypeAndBaseUrlAndDestinationPathAndClientIdAndAuthType(
                integrationType,
                baseUrl,
                destinationPath,
                clientId,
                authType
        ).map(mapper::toDomain);
    }


    @Override
    public List<ServiceIntegration> findAll() {
        return jpaRepository.findAll().stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<ServiceIntegration> findByEnabled(boolean enabled) {
        return jpaRepository.findByEnabled(enabled).stream().map(mapper::toDomain).toList();
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);

    }

    @Override
    public boolean existsById(UUID id) {
        return jpaRepository.existsById(id);
    }
}
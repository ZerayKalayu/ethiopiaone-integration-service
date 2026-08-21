// infrastructure/persistence/adapter/ServiceRequestRepositoryAdapter.java
package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.ServiceRequestRepository;
import com.ethiopiaone.integration.domain.enums.RequestStatus;
import com.ethiopiaone.integration.domain.model.ServiceRequest;
import com.ethiopiaone.integration.infrastructure.persistence.repository.ServiceRequestJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ServiceRequestRepositoryAdapter implements ServiceRequestRepository {

    private final ServiceRequestJpaRepository jpaRepository;
    private final ServiceRequestPersistenceMapper mapper;

    @Override
    public ServiceRequest save(ServiceRequest request) {
        return mapper.toDomain(
                jpaRepository.save(mapper.toEntity(request))
        );
    }

    @Override
    public Optional<ServiceRequest> findById(UUID id) {
        return jpaRepository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<ServiceRequest> findByCitizenProfileId(UUID citizenProfileId) {
        return jpaRepository.findByCitizenProfileId(citizenProfileId)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<ServiceRequest> findByStatus(RequestStatus status) {
        return jpaRepository.findByStatus(status)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<ServiceRequest> findByServiceIntegrationId(UUID integrationId) {
        return jpaRepository.findByServiceIntegrationId(integrationId)
                .stream().map(mapper::toDomain).toList();
    }
}
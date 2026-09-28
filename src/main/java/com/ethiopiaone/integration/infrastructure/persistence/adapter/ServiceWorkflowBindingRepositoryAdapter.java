package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.ServiceWorkflowBindingRepository;
import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;
import com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper.ServiceWorkflowBindingPersistenceMapper;
import com.ethiopiaone.integration.infrastructure.persistence.repository.ServiceWorkflowBindingJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ServiceWorkflowBindingRepositoryAdapter
        implements ServiceWorkflowBindingRepository {

    private final ServiceWorkflowBindingJpaRepository jpaRepository;
    private final ServiceWorkflowBindingPersistenceMapper mapper;

    @Override
    public ServiceWorkflowBinding save(ServiceWorkflowBinding binding) {
        return mapper.toDomain(jpaRepository.save(mapper.toEntity(binding)));
    }

    @Override
    public Optional<ServiceWorkflowBinding> findById(UUID id) {
        return jpaRepository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<ServiceWorkflowBinding> findByServiceId(UUID serviceId) {
        // findFirst ... keeps the Optional contract resilient if stale duplicates accumulate.
        return jpaRepository.findFirstByServiceIdOrderByCreatedAtDesc(serviceId).map(mapper::toDomain);
    }

    @Override
    public Optional<ServiceWorkflowBinding> findByServiceCategory(String serviceCategory) {
        return jpaRepository.findFirstByServiceCategoryOrderByCreatedAtDesc(serviceCategory).map(mapper::toDomain);
    }

    @Override
    public List<ServiceWorkflowBinding> findAll() {
        return jpaRepository.findAll().stream().map(mapper::toDomain).toList();
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
    }
}

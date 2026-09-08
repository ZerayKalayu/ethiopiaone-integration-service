package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.PublicServiceTypeRepository;
import com.ethiopiaone.integration.domain.model.PublicServiceType;
import com.ethiopiaone.integration.infrastructure.persistence.entity.PublicServiceTypeJpaEntity;
import com.ethiopiaone.integration.infrastructure.persistence.repository.PublicServiceTypeJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class PublicServiceTypeAdapter implements PublicServiceTypeRepository {

    private final PublicServiceTypeJpaRepository jpaRepository;

    @Override
    public PublicServiceType save(PublicServiceType t) {
        return toDomain(jpaRepository.save(toEntity(t)));
    }

    @Override
    public Optional<PublicServiceType> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<PublicServiceType> findByServiceIdAndTypeCode(UUID serviceId, String typeCode) {
        return jpaRepository.findByServiceIdAndTypeCode(serviceId, typeCode).map(this::toDomain);
    }

    @Override
    public List<PublicServiceType> findByServiceId(UUID serviceId) {
        return jpaRepository.findByServiceIdOrderByDisplayNameAsc(serviceId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<PublicServiceType> findAll() {
        return jpaRepository.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
    }

    private PublicServiceTypeJpaEntity toEntity(PublicServiceType t) {
        return PublicServiceTypeJpaEntity.builder()
                .id(t.getId())
                .serviceId(t.getServiceId())
                .typeCode(t.getTypeCode())
                .displayName(t.getDisplayName())
                .cost(t.getCost())
                .processingDays(t.getProcessingDays())
                .active(t.isActive())
                .createdAt(t.getCreatedAt())
                .updatedAt(t.getUpdatedAt())
                .build();
    }

    private PublicServiceType toDomain(PublicServiceTypeJpaEntity e) {
        return PublicServiceType.builder()
                .id(e.getId())
                .serviceId(e.getServiceId())
                .typeCode(e.getTypeCode())
                .displayName(e.getDisplayName())
                .cost(e.getCost())
                .processingDays(e.getProcessingDays())
                .active(e.isActive())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}

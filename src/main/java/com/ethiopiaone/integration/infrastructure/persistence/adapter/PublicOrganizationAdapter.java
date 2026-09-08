package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.PublicOrganizationRepository;
import com.ethiopiaone.integration.domain.model.PublicOrganization;
import com.ethiopiaone.integration.infrastructure.persistence.entity.PublicOrganizationJpaEntity;
import com.ethiopiaone.integration.infrastructure.persistence.repository.PublicOrganizationJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class PublicOrganizationAdapter implements PublicOrganizationRepository {

    private final PublicOrganizationJpaRepository jpaRepository;

    @Override
    public PublicOrganization save(PublicOrganization o) {
        return toDomain(jpaRepository.save(toEntity(o)));
    }

    @Override
    public Optional<PublicOrganization> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<PublicOrganization> findByCode(String code) {
        return jpaRepository.findByCode(code).map(this::toDomain);
    }

    @Override
    public List<PublicOrganization> findAll() {
        return jpaRepository.findAllByOrderByNameAsc().stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsByCode(String code) {
        return jpaRepository.existsByCode(code);
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
    }

    private PublicOrganizationJpaEntity toEntity(PublicOrganization o) {
        return PublicOrganizationJpaEntity.builder()
                .id(o.getId())
                .code(o.getCode())
                .name(o.getName())
                .description(o.getDescription())
                .active(o.isActive())
                .createdAt(o.getCreatedAt())
                .updatedAt(o.getUpdatedAt())
                .build();
    }

    private PublicOrganization toDomain(PublicOrganizationJpaEntity e) {
        return PublicOrganization.builder()
                .id(e.getId())
                .code(e.getCode())
                .name(e.getName())
                .description(e.getDescription())
                .active(e.isActive())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}

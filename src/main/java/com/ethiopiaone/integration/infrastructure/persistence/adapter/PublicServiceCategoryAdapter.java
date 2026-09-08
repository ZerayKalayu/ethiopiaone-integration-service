package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.PublicServiceCategoryRepository;
import com.ethiopiaone.integration.domain.model.PublicServiceCategory;
import com.ethiopiaone.integration.infrastructure.persistence.entity.PublicServiceCategoryJpaEntity;
import com.ethiopiaone.integration.infrastructure.persistence.repository.PublicServiceCategoryJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class PublicServiceCategoryAdapter implements PublicServiceCategoryRepository {

    private final PublicServiceCategoryJpaRepository jpaRepository;

    @Override
    public PublicServiceCategory save(PublicServiceCategory c) {
        return toDomain(jpaRepository.save(toEntity(c)));
    }

    @Override
    public Optional<PublicServiceCategory> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public List<PublicServiceCategory> findAll() {
        return jpaRepository.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsByCode(String code) {
        return jpaRepository.existsByCode(code);
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
    }

    private PublicServiceCategoryJpaEntity toEntity(PublicServiceCategory c) {
        return PublicServiceCategoryJpaEntity.builder()
                .id(c.getId())
                .code(c.getCode())
                .name(c.getName())
                .description(c.getDescription())
                .active(c.isActive())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .build();
    }

    private PublicServiceCategory toDomain(PublicServiceCategoryJpaEntity e) {
        return PublicServiceCategory.builder()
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

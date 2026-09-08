package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.PublicServiceRepository;
import com.ethiopiaone.integration.domain.model.PublicService;
import com.ethiopiaone.integration.infrastructure.persistence.entity.PublicServiceJpaEntity;
import com.ethiopiaone.integration.infrastructure.persistence.repository.PublicServiceJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class PublicServiceAdapter implements PublicServiceRepository {

    private final PublicServiceJpaRepository jpaRepository;

    @Override
    public PublicService save(PublicService s) {
        return toDomain(jpaRepository.save(toEntity(s)));
    }

    @Override
    public Optional<PublicService> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<PublicService> findByBpmnProcessId(String bpmnProcessId) {
        return jpaRepository.findByBpmnProcessId(bpmnProcessId).map(this::toDomain);
    }

    @Override
    public List<PublicService> findByCategoryId(UUID categoryId) {
        return jpaRepository.findByCategoryIdOrderByNameAsc(categoryId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<PublicService> findByCategoryIdAndStatus(UUID categoryId, String status) {
        return jpaRepository.findByCategoryIdAndStatusOrderByNameAsc(categoryId, status).stream().map(this::toDomain).toList();
    }

    @Override
    public List<PublicService> findAll() {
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

    private PublicServiceJpaEntity toEntity(PublicService s) {
        return PublicServiceJpaEntity.builder()
                .id(s.getId())
                .categoryId(s.getCategoryId())
                .orgId(s.getOrgId())
                .code(s.getCode())
                .name(s.getName())
                .description(s.getDescription())
                .status(s.getStatus())
                .bpmnProcessId(s.getBpmnProcessId())
                .defaultCost(s.getDefaultCost())
                .defaultProcessingDays(s.getDefaultProcessingDays())
                .requiresDocuments(s.isRequiresDocuments())
                .online(s.isOnline())
                .createdAt(s.getCreatedAt())
                .updatedAt(s.getUpdatedAt())
                .build();
    }

    private PublicService toDomain(PublicServiceJpaEntity e) {
        return PublicService.builder()
                .id(e.getId())
                .categoryId(e.getCategoryId())
                .orgId(e.getOrgId())
                .code(e.getCode())
                .name(e.getName())
                .description(e.getDescription())
                .status(e.getStatus())
                .bpmnProcessId(e.getBpmnProcessId())
                .defaultCost(e.getDefaultCost())
                .defaultProcessingDays(e.getDefaultProcessingDays())
                .requiresDocuments(e.isRequiresDocuments())
                .online(e.isOnline())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}

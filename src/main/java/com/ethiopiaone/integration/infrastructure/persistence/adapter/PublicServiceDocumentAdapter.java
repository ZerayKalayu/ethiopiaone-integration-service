package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.PublicServiceDocumentRepository;
import com.ethiopiaone.integration.domain.model.PublicServiceDocument;
import com.ethiopiaone.integration.infrastructure.persistence.entity.PublicServiceDocumentJpaEntity;
import com.ethiopiaone.integration.infrastructure.persistence.repository.PublicServiceDocumentJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class PublicServiceDocumentAdapter implements PublicServiceDocumentRepository {

    private final PublicServiceDocumentJpaRepository jpaRepository;

    @Override
    public PublicServiceDocument save(PublicServiceDocument d) {
        return toDomain(jpaRepository.save(toEntity(d)));
    }

    @Override
    public Optional<PublicServiceDocument> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public List<PublicServiceDocument> findByServiceTypeId(UUID serviceTypeId) {
        return jpaRepository.findByServiceTypeIdOrderByDocumentNameAsc(serviceTypeId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<PublicServiceDocument> findAll() {
        return jpaRepository.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
    }

    private PublicServiceDocumentJpaEntity toEntity(PublicServiceDocument d) {
        return PublicServiceDocumentJpaEntity.builder()
                .id(d.getId())
                .serviceTypeId(d.getServiceTypeId())
                .documentName(d.getDocumentName())
                .documentCode(d.getDocumentCode())
                .mandatory(d.isMandatory())
                .maxCount(d.getMaxCount())
                .build();
    }

    private PublicServiceDocument toDomain(PublicServiceDocumentJpaEntity e) {
        return PublicServiceDocument.builder()
                .id(e.getId())
                .serviceTypeId(e.getServiceTypeId())
                .documentName(e.getDocumentName())
                .documentCode(e.getDocumentCode())
                .mandatory(e.isMandatory())
                .maxCount(e.getMaxCount())
                .build();
    }
}

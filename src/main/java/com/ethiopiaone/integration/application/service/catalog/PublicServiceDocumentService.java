package com.ethiopiaone.integration.application.service.catalog;

import com.ethiopiaone.integration.application.port.out.PublicServiceDocumentRepository;
import com.ethiopiaone.integration.application.port.out.PublicServiceTypeRepository;
import com.ethiopiaone.integration.domain.exception.CatalogNotFoundException;
import com.ethiopiaone.integration.domain.exception.CatalogValidationException;
import com.ethiopiaone.integration.domain.model.PublicServiceDocument;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PublicServiceDocumentService {

    private final PublicServiceDocumentRepository repository;
    private final PublicServiceTypeRepository typeRepository;

    @Transactional
    public PublicServiceDocument create(UUID serviceTypeId, String documentName, String documentCode,
                                        Boolean mandatory, Integer maxCount) {
        if (serviceTypeId == null || typeRepository.findById(serviceTypeId).isEmpty()) {
            throw new CatalogValidationException("service type not found for id: " + serviceTypeId);
        }
        if (documentName == null || documentName.isBlank()) {
            throw new CatalogValidationException("document name is required");
        }
        if (documentCode == null || documentCode.isBlank()) {
            throw new CatalogValidationException("document code is required");
        }
        PublicServiceDocument document = PublicServiceDocument.builder()
                .id(UUID.randomUUID())
                .serviceTypeId(serviceTypeId)
                .documentName(documentName)
                .documentCode(documentCode.trim().toUpperCase().replace(' ', '_'))
                .mandatory(Boolean.TRUE.equals(mandatory))
                .maxCount(maxCount == null || maxCount < 1 ? 1 : maxCount)
                .build();
        return repository.save(document);
    }

    @Transactional
    public PublicServiceDocument update(UUID id, String documentName, String documentCode,
                                        Boolean mandatory, Integer maxCount) {
        PublicServiceDocument existing = get(id);
        if (documentName != null && !documentName.isBlank()) existing.setDocumentName(documentName);
        if (documentCode != null && !documentCode.isBlank())
            existing.setDocumentCode(documentCode.trim().toUpperCase().replace(' ', '_'));
        if (mandatory != null) existing.setMandatory(mandatory);
        if (maxCount != null && maxCount >= 1) existing.setMaxCount(maxCount);
        return repository.save(existing);
    }

    @Transactional(readOnly = true)
    public PublicServiceDocument get(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new CatalogNotFoundException("public service document", id));
    }

    @Transactional(readOnly = true)
    public List<PublicServiceDocument> listByServiceType(UUID serviceTypeId) {
        return repository.findByServiceTypeId(serviceTypeId);
    }

    @Transactional(readOnly = true)
    public List<PublicServiceDocument> list() {
        return repository.findAll();
    }

    @Transactional
    public void delete(UUID id) {
        repository.deleteById(id);
    }
}

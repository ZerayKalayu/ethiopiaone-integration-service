package com.ethiopiaone.integration.application.service.catalog;

import com.ethiopiaone.integration.application.port.out.PublicServiceRepository;
import com.ethiopiaone.integration.application.port.out.PublicServiceTypeRepository;
import com.ethiopiaone.integration.domain.exception.CatalogNotFoundException;
import com.ethiopiaone.integration.domain.exception.CatalogValidationException;
import com.ethiopiaone.integration.domain.model.PublicServiceType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PublicServiceTypeService {

    private final PublicServiceTypeRepository repository;
    private final PublicServiceRepository serviceRepository;

    @Transactional
    public PublicServiceType create(UUID serviceId, String typeCode, String displayName,
                                    BigDecimal cost, Integer processingDays, boolean active) {
        if (serviceId == null || serviceRepository.findById(serviceId).isEmpty()) {
            throw new CatalogValidationException("service not found for id: " + serviceId);
        }
        if (typeCode == null || typeCode.isBlank()) {
            throw new CatalogValidationException("type code is required");
        }
        if (repository.findByServiceIdAndTypeCode(serviceId, typeCode.trim().toLowerCase()).isPresent()) {
            throw new CatalogValidationException("type already exists for service: " + typeCode);
        }
        if (displayName == null || displayName.isBlank()) {
            throw new CatalogValidationException("type display name is required");
        }
        PublicServiceType type = PublicServiceType.builder()
                .id(UUID.randomUUID())
                .serviceId(serviceId)
                .typeCode(typeCode.trim().toLowerCase())
                .displayName(displayName)
                .cost(cost)
                .processingDays(processingDays)
                .active(active)
                .build();
        return repository.save(type);
    }

    @Transactional
    public PublicServiceType update(UUID id, String typeCode, String displayName,
                                    BigDecimal cost, Integer processingDays, Boolean active) {
        PublicServiceType existing = get(id);
        if (typeCode != null && !typeCode.isBlank()) existing.setTypeCode(typeCode.trim().toLowerCase());
        if (displayName != null && !displayName.isBlank()) existing.setDisplayName(displayName);
        if (cost != null) existing.setCost(cost);
        if (processingDays != null) existing.setProcessingDays(processingDays);
        if (active != null) existing.setActive(active);
        return repository.save(existing);
    }

    @Transactional(readOnly = true)
    public PublicServiceType get(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new CatalogNotFoundException("public service type", id));
    }

    @Transactional(readOnly = true)
    public List<PublicServiceType> listByService(UUID serviceId) {
        return repository.findByServiceId(serviceId);
    }

    @Transactional(readOnly = true)
    public List<PublicServiceType> list() {
        return repository.findAll();
    }

    @Transactional
    public void delete(UUID id) {
        repository.deleteById(id);
    }
}

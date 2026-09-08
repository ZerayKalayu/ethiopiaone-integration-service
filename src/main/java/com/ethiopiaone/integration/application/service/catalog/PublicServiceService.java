package com.ethiopiaone.integration.application.service.catalog;

import com.ethiopiaone.integration.application.port.out.PublicOrganizationRepository;
import com.ethiopiaone.integration.application.port.out.PublicServiceCategoryRepository;
import com.ethiopiaone.integration.application.port.out.PublicServiceRepository;
import com.ethiopiaone.integration.domain.exception.CatalogNotFoundException;
import com.ethiopiaone.integration.domain.exception.CatalogValidationException;
import com.ethiopiaone.integration.domain.model.PublicService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PublicServiceService {

    private static final Set<String> STATUSES = Set.of("DRAFT", "ACTIVE", "INACTIVE", "RETIRED");

    private final PublicServiceRepository repository;
    private final PublicServiceCategoryRepository categoryRepository;
    private final PublicOrganizationRepository organizationRepository;

    @Transactional
    public PublicService create(UUID categoryId, UUID orgId, String code, String name, String description,
                                String status, String bpmnProcessId, BigDecimal defaultCost,
                                Integer defaultProcessingDays, Boolean requiresDocuments, Boolean online) {
        if (categoryId == null || categoryRepository.findById(categoryId).isEmpty()) {
            throw new CatalogValidationException("category not found for id: " + categoryId);
        }
        if (orgId == null || organizationRepository.findById(orgId).isEmpty()) {
            throw new CatalogValidationException("organization not found for id: " + orgId);
        }
        validate(code, name, status);
        PublicService service = PublicService.builder()
                .id(UUID.randomUUID())
                .categoryId(categoryId)
                .orgId(orgId)
                .code(normalize(code))
                .name(name)
                .description(description)
                .status(status == null ? "DRAFT" : status)
                .bpmnProcessId(bpmnProcessId)
                .defaultCost(defaultCost)
                .defaultProcessingDays(defaultProcessingDays)
                .requiresDocuments(Boolean.TRUE.equals(requiresDocuments))
                .online(Boolean.TRUE.equals(online))
                .build();
        return repository.save(service);
    }

    @Transactional
    public PublicService update(UUID id, UUID categoryId, UUID orgId, String code, String name, String description,
                                String status, String bpmnProcessId, BigDecimal defaultCost,
                                Integer defaultProcessingDays, Boolean requiresDocuments, Boolean online) {
        PublicService existing = get(id);
        if (categoryId != null) {
            if (categoryRepository.findById(categoryId).isEmpty()) {
                throw new CatalogValidationException("category not found for id: " + categoryId);
            }
            existing.setCategoryId(categoryId);
        }
        if (orgId != null) {
            if (organizationRepository.findById(orgId).isEmpty()) {
                throw new CatalogValidationException("organization not found for id: " + orgId);
            }
            existing.setOrgId(orgId);
        }
        if (code != null && !code.isBlank()) existing.setCode(normalize(code));
        if (name != null && !name.isBlank()) existing.setName(name);
        if (description != null) existing.setDescription(description);
        if (status != null) {
            if (!STATUSES.contains(status)) throw new CatalogValidationException("invalid status: " + status);
            existing.setStatus(status);
        }
        if (bpmnProcessId != null) existing.setBpmnProcessId(bpmnProcessId);
        if (defaultCost != null) existing.setDefaultCost(defaultCost);
        if (defaultProcessingDays != null) existing.setDefaultProcessingDays(defaultProcessingDays);
        if (requiresDocuments != null) existing.setRequiresDocuments(requiresDocuments);
        if (online != null) existing.setOnline(online);
        return repository.save(existing);
    }

    @Transactional(readOnly = true)
    public PublicService get(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new CatalogNotFoundException("public service", id));
    }

    @Transactional(readOnly = true)
    public List<PublicService> list() {
        return repository.findAll();
    }

    @Transactional(readOnly = true)
    public List<PublicService> listByCategory(UUID categoryId) {
        return repository.findByCategoryId(categoryId);
    }

    @Transactional(readOnly = true)
    public List<PublicService> listActiveByCategory(UUID categoryId) {
        return repository.findByCategoryIdAndStatus(categoryId, "ACTIVE");
    }

    @Transactional
    public void delete(UUID id) {
        repository.deleteById(id);
    }

    private void validate(String code, String name, String status) {
        if (code == null || code.isBlank()) {
            throw new CatalogValidationException("service code is required");
        }
        if (repository.existsByCode(normalize(code))) {
            throw new CatalogValidationException("service code already exists: " + code);
        }
        if (name == null || name.isBlank()) {
            throw new CatalogValidationException("service name is required");
        }
        if (status != null && !STATUSES.contains(status)) {
            throw new CatalogValidationException("invalid status: " + status);
        }
    }

    private String normalize(String code) {
        return code.trim().toUpperCase().replace(' ', '_');
    }
}

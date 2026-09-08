package com.ethiopiaone.integration.application.service.catalog;

import com.ethiopiaone.integration.application.port.out.PublicOrganizationRepository;
import com.ethiopiaone.integration.domain.exception.CatalogNotFoundException;
import com.ethiopiaone.integration.domain.exception.CatalogValidationException;
import com.ethiopiaone.integration.domain.model.PublicOrganization;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PublicOrganizationService {

    private final PublicOrganizationRepository repository;

    @Transactional
    public PublicOrganization create(String code, String name, String description, boolean active) {
        validate(code, name);
        PublicOrganization organization = PublicOrganization.builder()
                .id(UUID.randomUUID())
                .code(normalize(code))
                .name(name)
                .description(description)
                .active(active)
                .build();
        return repository.save(organization);
    }

    @Transactional
    public PublicOrganization update(UUID id, String code, String name, String description, Boolean active) {
        PublicOrganization existing = get(id);
        if (code != null && !code.isBlank()) existing.setCode(normalize(code));
        if (name != null && !name.isBlank()) existing.setName(name);
        if (description != null) existing.setDescription(description);
        if (active != null) existing.setActive(active);
        return repository.save(existing);
    }

    @Transactional(readOnly = true)
    public PublicOrganization get(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new CatalogNotFoundException("public organization", id));
    }

    @Transactional(readOnly = true)
    public List<PublicOrganization> list() {
        return repository.findAll();
    }

    @Transactional
    public void delete(UUID id) {
        repository.deleteById(id);
    }

    private void validate(String code, String name) {
        if (code == null || code.isBlank()) {
            throw new CatalogValidationException("organization code is required");
        }
        if (repository.existsByCode(normalize(code))) {
            throw new CatalogValidationException("organization code already exists: " + code);
        }
        if (name == null || name.isBlank()) {
            throw new CatalogValidationException("organization name is required");
        }
    }

    private String normalize(String code) {
        return code.trim().toUpperCase().replace(' ', '_');
    }
}

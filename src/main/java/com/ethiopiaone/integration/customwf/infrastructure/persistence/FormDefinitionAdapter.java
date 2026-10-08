package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.application.port.out.FormDefinitionRepository;
import com.ethiopiaone.integration.customwf.domain.enums.FormDefinitionStatus;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.repository.FormDefinitionJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class FormDefinitionAdapter implements FormDefinitionRepository {

    private final FormDefinitionJpaRepository repo;
    private final FormDefinitionPersistenceMapper mapper;

    @Override
    public FormDefinition save(FormDefinition form) {
        return mapper.toDomain(repo.save(mapper.toEntity(form)));
    }

    /**
     * The resolution rule, in the order it is written: the typed
     * {@code (serviceId, serviceType)} published row first, then the service-wide
     * {@code (serviceId, NULL)} row. The fallback is what lets a service with no
     * sub-types (Business Registration) still have a form.
     */
    @Override
    public Optional<FormDefinition> findPublishedForService(UUID serviceId, String serviceType) {
        return repo.findByServiceIdAndServiceTypeAndStatus(serviceId, serviceType, FormDefinitionStatus.PUBLISHED)
                .or(() -> repo.findByServiceIdAndServiceTypeIsNullAndStatus(
                        serviceId, FormDefinitionStatus.PUBLISHED))
                .map(mapper::toDomain);
    }

    @Override
    public Optional<FormDefinition> findPublishedForKey(String formKey) {
        if (formKey == null || formKey.isBlank()) {
            return Optional.empty();
        }
        return repo.findByFormKeyAndStatus(formKey.trim(), FormDefinitionStatus.PUBLISHED)
                .map(mapper::toDomain);
    }

    @Override
    public List<FormDefinition> list() {
        return repo.findAll().stream().map(mapper::toDomain).toList();
    }
}

package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence port for the versioned service form catalog.
 */
public interface FormDefinitionRepository {

    FormDefinition save(FormDefinition form);

    /**
     * The live form for a service at a given type code, resolved by the
     * documented rule: the {@code (serviceId, serviceType)} published row first,
     * then the service-wide {@code (serviceId, NULL)} row as the fallback.
     * Empty when neither is published.
     */
    Optional<FormDefinition> findPublishedForService(UUID serviceId, String serviceType);

    /**
     * The PUBLISHED row carrying an authored {@code formKey} (V45), the read a
     * {@code <ethio:formDefinition formKey="..."/>} reference resolves through.
     * Empty for a key no published row carries — including the NULL key of
     * pre-V45 forms, which are not reachable by key at all.
     */
    Optional<FormDefinition> findPublishedForKey(String formKey);

    List<FormDefinition> list();
}

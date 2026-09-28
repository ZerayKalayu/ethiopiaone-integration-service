package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.PublicOrganization;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PublicOrganizationRepository {

    PublicOrganization save(PublicOrganization organization);

    Optional<PublicOrganization> findById(UUID id);

    Optional<PublicOrganization> findByCode(String code);

    List<PublicOrganization> findAll();

    boolean existsByCode(String code);

    void deleteById(UUID id);
}

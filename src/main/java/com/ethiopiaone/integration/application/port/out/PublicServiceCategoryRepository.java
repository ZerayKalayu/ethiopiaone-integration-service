package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.PublicServiceCategory;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PublicServiceCategoryRepository {

    PublicServiceCategory save(PublicServiceCategory category);

    Optional<PublicServiceCategory> findById(UUID id);

    List<PublicServiceCategory> findAll();

    boolean existsByCode(String code);

    void deleteById(UUID id);
}

package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.PublicServiceDocument;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PublicServiceDocumentRepository {

    PublicServiceDocument save(PublicServiceDocument document);

    Optional<PublicServiceDocument> findById(UUID id);

    List<PublicServiceDocument> findByServiceTypeId(UUID serviceTypeId);

    List<PublicServiceDocument> findAll();

    void deleteById(UUID id);
}

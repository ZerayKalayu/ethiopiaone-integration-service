// application/port/out/UploadedDocumentRepository.java
package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.UploadedDocument;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UploadedDocumentRepository {

    UploadedDocument save(UploadedDocument document);

    Optional<UploadedDocument> findById(UUID id);

    List<UploadedDocument> findByApplicationId(UUID applicationId);

    void deleteById(UUID id);
}

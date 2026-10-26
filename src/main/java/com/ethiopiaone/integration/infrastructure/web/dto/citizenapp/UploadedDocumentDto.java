// infrastructure/web/dto/citizenapp/UploadedDocumentDto.java
package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

/**
 * Document reference as sent by the citizen UI.
 *
 * <p>The UI includes the MinIO coordinates ({@code bucketName}, {@code objectName}) next to the
 * resolved {@code storageUrl}. They are accepted here so the browser payload binds, but the
 * submit path derives both values from {@code storageUrl} when it writes
 * {@code uploaded_documents} (see {@code CitizenApplicationService.saveDocumentsToTable}).
 * Unknown extras are tolerated so an evolving frontend payload can never break submission.</p>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UploadedDocumentDto(
        UUID id,
        String originalFileName,
        String contentType,
        long size,
        String storageUrl,
        String bucketName,
        String objectName
) {}
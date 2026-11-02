// infrastructure/web/dto/multifile/MultiFileFileMetaResponse.java
package com.ethiopiaone.integration.infrastructure.web.dto.multifile;

/**
 * One uploaded file as returned to the citizen apply page.
 *
 * <p>The field names are the ones the UI needs to build an
 * {@code uploadedDocuments} entry for the submit payload, so the same object
 * can be echoed back unchanged:</p>
 * <ul>
 *   <li>{@code sizeBytes} → {@code size}</li>
 *   <li>{@code mimeType} → {@code contentType}</li>
 *   <li>{@code downloadUrl} → {@code storageUrl}</li>
 *   <li>{@code storedName} → {@code objectName}</li>
 * </ul>
 */
public record MultiFileFileMetaResponse(
        String id,
        String fieldKey,
        String originalName,
        String storedName,
        String mimeType,
        long sizeBytes,
        String checksumSha256,
        String bucketName,
        String downloadUrl
) {}

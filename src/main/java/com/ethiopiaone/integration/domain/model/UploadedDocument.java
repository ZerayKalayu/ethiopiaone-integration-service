// domain/model/UploadedDocument.java
package com.ethiopiaone.integration.domain.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;
import java.util.UUID;

public record UploadedDocument(
        UUID id,
        UUID applicationId,
        @JsonProperty("originalFileName") String originalFilename,
        String contentType,
        long size,
        String bucketName,
        String objectName,
        String storageUrl,
        LocalDateTime uploadedAt
) {
    public static UploadedDocument create(
            UUID applicationId,
            String originalFilename,
            String contentType,
            long size,
            String bucketName,
            String objectName,
            String storageUrl
    ) {
        return new UploadedDocument(
                UUID.randomUUID(),
                applicationId,
                originalFilename,
                contentType,
                size,
                bucketName,
                objectName,
                storageUrl,
                LocalDateTime.now()
        );
    }
}

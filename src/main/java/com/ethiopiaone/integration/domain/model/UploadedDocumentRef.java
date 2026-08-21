// domain/model/UploadedDocumentRef.java
package com.ethiopiaone.integration.domain.model;

import java.util.UUID;

public record UploadedDocumentRef(
        UUID id,
        String originalFileName,
        String contentType,
        long size,
        String storageUrl
) {}
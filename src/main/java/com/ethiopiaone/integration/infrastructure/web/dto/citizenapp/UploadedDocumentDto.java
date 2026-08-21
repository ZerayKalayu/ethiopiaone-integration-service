// infrastructure/web/dto/citizenapp/UploadedDocumentDto.java
package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

import java.util.UUID;

public record UploadedDocumentDto(
        UUID id,
        String originalFileName,
        String contentType,
        long size,
        String storageUrl
) {}
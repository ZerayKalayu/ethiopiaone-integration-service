// infrastructure/web/dto/serviceapplication/DocumentMetadataDto.java
package com.ethiopiaone.integration.infrastructure.web.dto.serviceapplication;

public record DocumentMetadataDto(
        String documentType,
        String fileName,
        String contentType,
        long fileSizeBytes
) {}
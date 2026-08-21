// domain/model/DocumentMetadata.java
package com.ethiopiaone.integration.domain.model;

public record DocumentMetadata(
        String documentType,
        String fileName,
        String contentType,
        long fileSizeBytes
) {}
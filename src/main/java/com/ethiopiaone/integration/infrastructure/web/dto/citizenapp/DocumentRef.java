package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

public record DocumentRef(
        String id,
        String originalFileName,
        String contentType,
        String downloadUrl
) {}

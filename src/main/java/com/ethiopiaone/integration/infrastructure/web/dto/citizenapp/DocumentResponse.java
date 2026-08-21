package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

import java.util.UUID;

public record DocumentResponse(

        UUID id,

        String originalFileName,

        String contentType,

        long size,

        String storageUrl

) {}
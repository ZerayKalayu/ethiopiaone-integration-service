package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The citizen UI posts MinIO coordinates ({@code bucketName}, {@code objectName}) alongside each
 * uploaded document. Before these were part of the record, {@code POST /submit} blew up with
 * "Unrecognized field \"bucketName\"" during binding. This test pins the wire contract with a
 * plain {@link ObjectMapper} (same default unknown-property behaviour Spring Boot uses for request
 * bodies) so the regression cannot come back.
 */
class UploadedDocumentDtoJsonTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    @DisplayName("binds bucketName/objectName and tolerates unknown extras")
    void bindsStorageCoordinatesAndIgnoresUnknownFields() throws Exception {
        UUID id = UUID.randomUUID();
        String json = """
                {
                  "id": "%s",
                  "originalFileName": "kebele-id.pdf",
                  "contentType": "application/pdf",
                  "size": 20480,
                  "storageUrl": "http://localhost:9000/citizen-docs/applications/2026/kebele-id.pdf",
                  "bucketName": "citizen-docs",
                  "objectName": "applications/2026/kebele-id.pdf",
                  "downloadUrl": "/api/v1/documents/%s/content"
                }
                """.formatted(id, id);

        UploadedDocumentDto dto = mapper.readValue(json, UploadedDocumentDto.class);

        assertThat(dto.id()).isEqualTo(id);
        assertThat(dto.originalFileName()).isEqualTo("kebele-id.pdf");
        assertThat(dto.contentType()).isEqualTo("application/pdf");
        assertThat(dto.size()).isEqualTo(20480L);
        assertThat(dto.storageUrl())
                .isEqualTo("http://localhost:9000/citizen-docs/applications/2026/kebele-id.pdf");
        assertThat(dto.bucketName()).isEqualTo("citizen-docs");
        assertThat(dto.objectName()).isEqualTo("applications/2026/kebele-id.pdf");
    }

    @Test
    @DisplayName("older payload without bucket/object still binds")
    void bindsLegacyPayloadWithoutStorageCoordinates() throws Exception {
        String json = """
                {
                  "id": "3f1a9c2e-8b7d-4a51-9e0c-2d6f4b8a1c33",
                  "originalFileName": "photo.jpg",
                  "contentType": "image/jpeg",
                  "size": 1024,
                  "storageUrl": "http://localhost:9000/citizen-docs/photo.jpg"
                }
                """;

        UploadedDocumentDto dto = mapper.readValue(json, UploadedDocumentDto.class);

        assertThat(dto.bucketName()).isNull();
        assertThat(dto.objectName()).isNull();
        assertThat(dto.size()).isEqualTo(1024L);
    }
}

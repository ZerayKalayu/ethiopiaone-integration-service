package com.ethiopiaone.integration.infrastructure.web.dto.citizenapp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression test for the 500 "Unrecognized field \"bucketName\"" on {@code POST /submit}: the
 * request body carries the MinIO coordinates on every {@code uploadedDocuments[]} entry, and an
 * older client may omit them. Binding must succeed for both shapes, and unknown top-level fields
 * must be tolerated too.
 *
 * <p>Uses a plain {@link ObjectMapper}, i.e. no Spring context.</p>
 */
class SubmitCitizenApplicationRequestJsonTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    @DisplayName("binds uploadedDocuments with and without bucketName/objectName")
    void bindsMixedUploadedDocuments() throws Exception {
        UUID serviceId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();
        UUID withCoordsId = UUID.randomUUID();
        UUID legacyId = UUID.randomUUID();

        String json = """
                {
                  "serviceId": "%s",
                  "applicationId": "%s",
                  "serviceName": "Residence Certificate",
                  "serviceCategory": "Civil Registration",
                  "serviceType": "individual",
                  "applicantInfo": {},
                  "serviceFormData": { "kebeleId": { "bucketName": "citizen-docs", "objectName": "a/b.pdf" } },
                  "someUnknownTopLevelField": { "nested": [1, 2, 3] },
                  "uploadedDocuments": [
                    {
                      "id": "%s",
                      "originalFileName": "kebele-id.pdf",
                      "contentType": "application/pdf",
                      "size": 20480,
                      "storageUrl": "http://localhost:9000/citizen-docs/applications/2026/kebele-id.pdf",
                      "bucketName": "citizen-docs",
                      "objectName": "applications/2026/kebele-id.pdf"
                    },
                    {
                      "id": "%s",
                      "originalFileName": "photo.jpg",
                      "contentType": "image/jpeg",
                      "size": 1024,
                      "storageUrl": "http://localhost:9000/citizen-docs/applications/2026/photo.jpg"
                    }
                  ]
                }
                """.formatted(serviceId, applicationId, withCoordsId, legacyId);

        SubmitCitizenApplicationRequest request =
                mapper.readValue(json, SubmitCitizenApplicationRequest.class);

        assertThat(request.serviceId()).isEqualTo(serviceId);
        assertThat(request.applicationId()).isEqualTo(applicationId);
        assertThat(request.serviceName()).isEqualTo("Residence Certificate");
        assertThat(request.uploadedDocuments()).hasSize(2);

        UploadedDocumentDto withCoords = request.uploadedDocuments().get(0);
        assertThat(withCoords.id()).isEqualTo(withCoordsId);
        assertThat(withCoords.bucketName()).isEqualTo("citizen-docs");
        assertThat(withCoords.objectName()).isEqualTo("applications/2026/kebele-id.pdf");

        UploadedDocumentDto legacy = request.uploadedDocuments().get(1);
        assertThat(legacy.id()).isEqualTo(legacyId);
        assertThat(legacy.originalFileName()).isEqualTo("photo.jpg");
        assertThat(legacy.size()).isEqualTo(1024L);
        assertThat(legacy.bucketName()).isNull();
        assertThat(legacy.objectName()).isNull();
    }
}

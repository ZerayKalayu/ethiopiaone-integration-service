package com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper;

import com.ethiopiaone.integration.domain.model.ApplicantInfo;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.UploadedDocumentRef;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CitizenApplicationPersistenceMapperTest {

    @Test
    void toEntity_doesNotThrowWhenUploadedDocumentIdIsNull() {
        CitizenApplicationPersistenceMapper mapper = new CitizenApplicationPersistenceMapper();

        ApplicantInfo applicantInfo = new ApplicantInfo(
                "Test User", null, null, null, null, null, "0900", "t@x.com",
                "Region", null, null, null, null);

        CitizenApplication application = CitizenApplication.builder()
                .serviceId(UUID.randomUUID())
                .serviceName("svc")
                .applicantInfo(applicantInfo)
                .uploadedDocuments(List.of(new UploadedDocumentRef(
                        null, "file.pdf", "application/pdf", 10L, "http://x")))
                .build();

        var entity = mapper.toEntity(application);

        assertThat(entity).isNotNull();
        assertThat(entity.getUploadedDocuments()).hasSize(1);
        Object id = entity.getUploadedDocuments().get(0).get("id");
        assertThat(id).isNotNull();
    }

    @Test
    void toEntity_handlesNullUploadedDocuments() {
        CitizenApplicationPersistenceMapper mapper = new CitizenApplicationPersistenceMapper();

        ApplicantInfo applicantInfo = new ApplicantInfo(
                "Test User", null, null, null, null, null, "0900", "t@x.com",
                "Region", null, null, null, null);

        CitizenApplication application = CitizenApplication.builder()
                .serviceId(UUID.randomUUID())
                .serviceName("svc")
                .applicantInfo(applicantInfo)
                .uploadedDocuments(null)
                .build();

        var entity = mapper.toEntity(application);

        assertThat(entity).isNotNull();
        assertThat(entity.getUploadedDocuments()).isEmpty();
    }
}

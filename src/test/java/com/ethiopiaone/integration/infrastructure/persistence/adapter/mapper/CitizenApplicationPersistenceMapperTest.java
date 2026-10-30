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

    @Test
    void toEntity_andBack_keepThePinnedFormVersion() {
        CitizenApplicationPersistenceMapper mapper = new CitizenApplicationPersistenceMapper();

        ApplicantInfo applicantInfo = new ApplicantInfo(
                "Test User", null, null, null, null, null, "0900", "t@x.com",
                "Region", null, null, null, null);

        CitizenApplication application = CitizenApplication.builder()
                .id(UUID.randomUUID())
                .serviceId(UUID.randomUUID())
                .serviceName("svc")
                .serviceCategory("PASSPORT")
                .serviceType("LOST")
                .applicantInfo(applicantInfo)
                .uploadedDocuments(List.of())
                .serviceFormData(java.util.Map.of("fullName", "Abebe"))
                .formDefinitionId(58L)
                .formVersion(18)
                .build();

        var entity = mapper.toEntity(application);
        assertThat(entity.getFormDefinitionId()).isEqualTo(58L);
        assertThat(entity.getFormVersion()).isEqualTo(18);

        CitizenApplication back = mapper.toDomain(entity);
        assertThat(back.getFormDefinitionId())
                .as("review must be able to ask for the exact version the citizen filled in")
                .isEqualTo(58L);
        assertThat(back.getFormVersion()).isEqualTo(18);
    }

    @Test
    void recordFormVersion_keepsTheFirstPin() {
        CitizenApplication application = CitizenApplication.builder().build();

        application.recordFormVersion(61L, 21);
        application.recordFormVersion(62L, 22);

        assertThat(application.getFormDefinitionId())
                .as("a correction resubmission must not move an in-flight application to a newer form")
                .isEqualTo(61L);
        assertThat(application.getFormVersion()).isEqualTo(21);
    }
}

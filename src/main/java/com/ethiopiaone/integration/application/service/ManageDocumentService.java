package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.UploadedDocumentRef;
import com.ethiopiaone.integration.infrastructure.storage.MinioStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ManageDocumentService {

    private final MinioStorageService minioService;
    private final CitizenApplicationRepository repository;

    // Upload document + save metadata in CitizenApplication
    public UploadedDocumentRef uploadDocument(
            MultipartFile file,
            CitizenApplication application
    ) {

        // Upload to MinIO
        String objectName =
                minioService.uploadMultipartFile(
                        application.getApplicationId().toString(),
                        file
                );

        // Generate pre-signed download URL
        String downloadUrl =
                minioService.generateDownloadUrl(objectName);

        UploadedDocumentRef document =
                new UploadedDocumentRef(
                        UUID.randomUUID(),
                        file.getOriginalFilename(),
                        file.getContentType(),
                        file.getSize(),
                        downloadUrl
                );

        List<UploadedDocumentRef> documents =
                new ArrayList<>();

        if (application.getUploadedDocuments() != null) {
            documents.addAll(application.getUploadedDocuments());
        }

        documents.add(document);

        CitizenApplication updated =
                CitizenApplication.builder()
                        .id(application.getId())
                        .serviceId(application.getServiceId())
                        .serviceName(application.getServiceName())
                        .serviceCategory(application.getServiceCategory())
                        .applicantInfo(application.getApplicantInfo())
                        .serviceFormData(application.getServiceFormData())
                        .uploadedDocuments(documents)
                        .applicationId(application.getApplicationId())
                        .applicationNumber(application.getApplicationNumber())
                        .applicationStatus(application.getApplicationStatus())
                        .reviewComment(application.getReviewComment())
                        .submittedAt(application.getSubmittedAt())
                        .updatedAt(LocalDateTime.now())
                        .build();

        repository.save(updated);

        return document;
    }
    // Get single document metadata
    public UploadedDocumentRef get(UUID applicationId) {

        CitizenApplication application =
                repository.findByApplicationId(applicationId)
                        .orElseThrow();

        return application.getUploadedDocuments()
                .getFirst();      // or get(0)
    }

    // List all documents for an application
    public List<UploadedDocumentRef> getByApplication(
            UUID applicationId
    ) {

        CitizenApplication application =
                repository.findByApplicationId(applicationId)
                        .orElseThrow();

        return application.getUploadedDocuments();
    }

    // Download file from MinIO
    public InputStream download(UUID applicationId) {

        UploadedDocumentRef document =
                get(applicationId);

        return minioService.downloadFile(
                extractObjectName(document.storageUrl())
        );
    }

    // Delete file from MinIO + remove metadata
    public void delete(UUID applicationId) {

        CitizenApplication application =
                repository.findByApplicationId(applicationId)
                        .orElseThrow();

        UploadedDocumentRef document =
                get(applicationId);

        minioService.deleteFile(
                extractObjectName(document.storageUrl())
        );

        repository.delete(application);
    }

    // Helper: extract MinIO object name from presigned URL
    private String extractObjectName(String storageUrl) {

        // Example:
        // http://minio:9000/citizen-docs/applications/4444-file.pdf?X-Amz...

        //String withoutQuery = storageUrl.split("\\\\?")[0];
        String withoutQuery = storageUrl.split("\\?")[0];

        String bucket = "/" + "citizen-docs" + "/";

        int idx = withoutQuery.indexOf(bucket);

        if (idx == -1) {
            throw new RuntimeException("Invalid MinIO URL: " + storageUrl);
        }

        return withoutQuery.substring(idx + bucket.length());
    }
}
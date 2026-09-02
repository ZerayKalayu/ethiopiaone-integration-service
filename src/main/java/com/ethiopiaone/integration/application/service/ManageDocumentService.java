package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.application.port.out.UploadedDocumentRepository;
import com.ethiopiaone.integration.domain.model.UploadedDocument;
import com.ethiopiaone.integration.infrastructure.storage.MinioProperties;
import com.ethiopiaone.integration.infrastructure.storage.MinioStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ManageDocumentService {

    private final MinioStorageService minioService;
    private final UploadedDocumentRepository documentRepository;
    private final MinioProperties minioProperties;

    // ── Upload ─────────────────────────────────────────────────────────────────

    public UploadedDocument uploadDocument(
            MultipartFile file,
            UUID applicationId
    ) {
        String objectName =
                "applications/" + applicationId
                        + "/" + UUID.randomUUID() + "-" + file.getOriginalFilename();

        try {
            minioService.uploadFile(
                    objectName,
                    file.getInputStream(),
                    file.getSize(),
                    file.getContentType()
            );
        } catch (Exception ex) {
            throw new RuntimeException(
                    "Failed to upload: " + file.getOriginalFilename(), ex);
        }

        String bucket = minioProperties.getCitizenDocsBucket();
        String storageUrl =
                minioProperties.getEndpoint()
                        + "/" + bucket + "/" + objectName;

        UploadedDocument document =
                UploadedDocument.create(
                        applicationId,
                        file.getOriginalFilename(),
                        file.getContentType(),
                        file.getSize(),
                        bucket,
                        objectName,
                        storageUrl
                );

        UploadedDocument saved = documentRepository.save(document);

        log.info("Document uploaded: id={} applicationId={} filename={}",
                saved.id(), applicationId, saved.originalFilename());

        return saved;
    }

    // ── Get by document ID ─────────────────────────────────────────────────────

    public UploadedDocument get(UUID id) {
        return documentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "Document not found: " + id));
    }

    // ── List all documents for an application ──────────────────────────────────

    public List<UploadedDocument> getByApplication(UUID applicationId) {
        return documentRepository.findByApplicationId(applicationId);
    }

    // ── Download (streaming) ───────────────────────────────────────────────────

    public InputStream download(UUID id) {
        UploadedDocument document = get(id);
        return minioService.downloadFile(document.objectName());
    }

    // ── Download from an explicit source endpoint/bucket (remote citizen portal) ─

    public InputStream downloadFromSource(
            String endpoint,
            String bucket,
            String objectName
    ) {
        return minioService.downloadFromSource(endpoint, bucket, objectName);
    }

    // ── Delete document only (NOT the application) ─────────────────────────────

    public void delete(UUID id) {
        UploadedDocument document = get(id);

        minioService.deleteFile(document.objectName());

        documentRepository.deleteById(id);

        log.info("Document deleted: id={} filename={}",
                id, document.originalFilename());
    }
}

// infrastructure/web/controller/CitizenApplicationDocumentController.java
package com.ethiopiaone.integration.infrastructure.web.controller;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.application.service.CitizenApplicationAccessGuard;
import com.ethiopiaone.integration.application.service.ManageDocumentService;
import com.ethiopiaone.integration.domain.exception.CitizenApplicationNotFoundException;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.UploadedDocument;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/documents")
@RequiredArgsConstructor
public class CitizenApplicationDocumentController {

    private final ManageDocumentService manageDocumentService;
    private final CitizenApplicationRepository citizenApplicationRepository;
    private final CitizenApplicationAccessGuard accessGuard;

    // ── Upload ─────────────────────────────────────────────────────────────────

    @PostMapping("/upload")
    public ResponseEntity<UploadedDocument> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam UUID applicationId
    ) {
        UploadedDocument document =
                manageDocumentService.uploadDocument(file, applicationId);

        return ResponseEntity.ok(document);
    }

    // ── Get metadata by document ID ────────────────────────────────────────────

    @GetMapping("/{id}")
    public ResponseEntity<UploadedDocument> get(
            @PathVariable UUID id
    ) {
        UploadedDocument document = manageDocumentService.get(id);
        assertDocumentOwner(document.applicationId());
        return ResponseEntity.ok(document);
    }

    // ── List all documents for an application (by UUID) ────────────────────────

    @GetMapping("/application/{applicationId}")
    public ResponseEntity<List<UploadedDocument>> listByApplication(
            @PathVariable UUID applicationId
    ) {
        assertApplicationOwner(applicationId);
        List<UploadedDocument> documents =
                manageDocumentService.getByApplication(applicationId);
        return ResponseEntity.ok(documents);
    }

    // ── List all documents by application number (APP-xxxx-xxxxxx) ─────────────

    @GetMapping("/by-application-number/{applicationNumber}")
    public ResponseEntity<List<UploadedDocument>> listByApplicationNumber(
            @PathVariable String applicationNumber
    ) {
        CitizenApplication app =
                citizenApplicationRepository
                        .findByApplicationNumber(applicationNumber)
                        .orElse(null);

        if (app == null) {
            return ResponseEntity.ok(List.of());
        }

        accessGuard.assertCanRead(app);

        List<UploadedDocument> documents =
                manageDocumentService.getByApplication(app.getApplicationId());
        return ResponseEntity.ok(documents);
    }

    // ── Download (streaming, local bucket) ─────────────────────────────────────

    @GetMapping("/{id}/download")
    public ResponseEntity<InputStreamResource> download(
            @PathVariable UUID id
    ) {
        UploadedDocument document = manageDocumentService.get(id);
        assertDocumentOwner(document.applicationId());

        InputStreamResource resource =
                new InputStreamResource(manageDocumentService.download(id));

        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\""
                                + document.originalFilename() + "\""
                )
                .contentType(
                        MediaType.parseMediaType(document.contentType())
                )
                .contentLength(document.size())
                .body(resource);
    }

    // ── Download from an explicit source endpoint/bucket (remote citizen portal) ─
    // Real-world path: citizen uploads to the remote portal's object store;
    // EthiopiaOne stores only a reference and fetches the object on demand.

    @GetMapping("/remote/download")
    public ResponseEntity<InputStreamResource> downloadFromSource(
            @RequestParam String endpoint,
            @RequestParam String bucket,
            @RequestParam String objectName
    ) {
        InputStreamResource resource = new InputStreamResource(
                manageDocumentService.downloadFromSource(endpoint, bucket, objectName));

        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + objectName + "\""
                )
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(resource);
    }

    // ── Delete document only ───────────────────────────────────────────────────

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id
    ) {
        manageDocumentService.delete(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Guards document reads addressed by application id. When the application
     * exists but is not readable by the caller, the shared guard raises 404 —
     * the same response as a missing application, so no existence is leaked.
     */
    private void assertApplicationOwner(UUID applicationId) {
        citizenApplicationRepository.findByApplicationId(applicationId)
                .ifPresent(accessGuard::assertCanRead);
    }

    private void assertDocumentOwner(UUID applicationId) {
        if (applicationId == null) {
            return;
        }
        CitizenApplication app = citizenApplicationRepository
                .findByApplicationId(applicationId)
                .orElseThrow(() -> new CitizenApplicationNotFoundException(applicationId));
        accessGuard.assertCanRead(app);
    }
}

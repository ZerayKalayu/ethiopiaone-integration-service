// infrastructure/web/controller/MultiFileUploadController.java
package com.ethiopiaone.integration.infrastructure.web.controller;

import com.ethiopiaone.integration.application.service.MultiFileLimits;
import com.ethiopiaone.integration.application.service.MultiFileProperties;
import com.ethiopiaone.integration.application.service.MultiFileUploadService;
import com.ethiopiaone.integration.domain.model.SubmissionFile;
import com.ethiopiaone.integration.infrastructure.web.dto.multifile.ListMultiFileFileMetaResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.multifile.MultiFileFileMetaResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/**
 * Multi-file uploads for citizen submissions.
 *
 * <p>{@code submissionId} is the client-generated application UUID the apply
 * page already uses. Accepts multiple files for a submission with optional fieldKey param.</p>
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/api/v2/submissions/{submissionId}/files", "/api/v1/submissions/{submissionId}/files"})
public class MultiFileUploadController {

    private final MultiFileUploadService multiFileService;
    private final MultiFileProperties properties;

    // ── POST: attach one or more files to a submission/field ──────────────────

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
                 produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<MultiFileFileMetaResponse>> uploadFiles(
            @PathVariable UUID submissionId,
            @RequestPart("files") List<MultipartFile> files,
            @RequestParam(value = "fieldKey", required = false) String fieldKey,
            @RequestParam(value = "maxFiles", required = false) Integer maxFiles,
            @RequestParam(value = "maxFileSizeMb", required = false) Integer maxFileSizeMb,
            @RequestParam(value = "maxTotalSizeMb", required = false) Integer maxTotalSizeMb,
            @RequestParam(value = "accept", required = false) String accept,
            Authentication authentication
    ) {
        MultiFileLimits limits = MultiFileLimits.resolve(properties, maxFiles, maxFileSizeMb, maxTotalSizeMb, accept);
        String effectiveFieldKey = (fieldKey != null && !fieldKey.isBlank()) ? fieldKey : "attachments";

        List<MultiFileFileMetaResponse> uploaded = multiFileService.uploadFiles(
                submissionId,
                effectiveFieldKey,
                files,
                limits,
                username(authentication)
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(uploaded);
    }

    // ── GET: list files for a submission, optionally scoped to one field ──────

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ListMultiFileFileMetaResponse> listFiles(
            @PathVariable UUID submissionId,
            @RequestParam(value = "fieldKey", required = false) String fieldKey
    ) {
        return ResponseEntity.ok(
                new ListMultiFileFileMetaResponse(multiFileService.listFiles(submissionId, fieldKey)));
    }

    // ── DELETE: remove one file from a submission ─────────────────────────────

    @DeleteMapping("/{fileId}")
    public ResponseEntity<Void> deleteFile(
            @PathVariable UUID submissionId,
            @PathVariable UUID fileId,
            Authentication authentication
    ) {
        multiFileService.deleteFile(submissionId, fileId, username(authentication));
        return ResponseEntity.noContent().build();
    }

    // ── GET: download one file (owner-restricted) ──────────────────────────────

    @GetMapping("/{fileId}/download")
    public ResponseEntity<InputStreamResource> downloadFile(
            @PathVariable UUID submissionId,
            @PathVariable UUID fileId,
            Authentication authentication
    ) {
        SubmissionFile file = multiFileService.getFileMetadata(
                submissionId, fileId, username(authentication));
        InputStreamResource resource = new InputStreamResource(
                multiFileService.downloadFile(submissionId, fileId, username(authentication)));

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + file.originalName() + "\"")
                .contentType(MediaType.parseMediaType(
                        file.mimeType() == null ? "application/octet-stream" : file.mimeType()))
                .contentLength(file.sizeBytes())
                .body(resource);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static String username(Authentication authentication) {
        return authentication == null || authentication.getName() == null
                ? "system"
                : authentication.getName();
    }
}

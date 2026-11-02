// infrastructure/web/controller/MultiFileUploadController.java
package com.ethiopiaone.integration.infrastructure.web.controller;

import com.ethiopiaone.integration.application.service.MultiFileLimits;
import com.ethiopiaone.integration.application.service.MultiFileUploadService;
import com.ethiopiaone.integration.infrastructure.web.dto.multifile.ListMultiFileFileMetaResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.multifile.MultiFileFileMetaResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/**
 * Multi-file uploads for one form field of one citizen submission.
 *
 * <p>{@code submissionId} is the client-generated application UUID the apply
 * page already uses, so a file can be attached before the application row
 * exists. The endpoint sits under {@code /api/v2} and is JWT-protected like the
 * rest of the API (the apply page is behind the auth guard).</p>
 *
 * <p>Limits are optional form fields: the citizen form schema supplies them,
 * and {@link MultiFileLimits} clamps whatever arrives to the platform ceiling.
 * </p>
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v2/submissions/{submissionId}/files")
public class MultiFileUploadController {

    private final MultiFileUploadService multiFileService;

    // ── POST: attach one or more files to a submission/field ──────────────────

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
                 produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<MultiFileFileMetaResponse>> uploadFiles(
            @PathVariable UUID submissionId,
            @RequestParam("fieldKey") String fieldKey,
            @RequestPart("files") List<MultipartFile> files,
            @RequestParam(value = "maxFiles", required = false) Integer maxFiles,
            @RequestParam(value = "maxFileSizeMb", required = false) Integer maxFileSizeMb,
            @RequestParam(value = "maxTotalSizeMb", required = false) Integer maxTotalSizeMb,
            @RequestParam(value = "accept", required = false) String accept,
            Authentication authentication
    ) {
        MultiFileLimits limits = MultiFileLimits.resolve(maxFiles, maxFileSizeMb, maxTotalSizeMb, accept);

        List<MultiFileFileMetaResponse> uploaded = multiFileService.uploadFiles(
                submissionId,
                fieldKey,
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
            @PathVariable UUID fileId
    ) {
        multiFileService.deleteFile(submissionId, fileId);
        return ResponseEntity.noContent().build();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static String username(Authentication authentication) {
        return authentication == null || authentication.getName() == null
                ? "system"
                : authentication.getName();
    }
}

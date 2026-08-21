// infrastructure/web/controller/DocumentController.java
package com.ethiopiaone.integration.infrastructure.web.controller;

import com.ethiopiaone.integration.infrastructure.storage.MinioStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;

@Slf4j
@RestController
@RequestMapping("/api/v1/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final MinioStorageService storageService;

    // ── Upload document ────────────────────────────────────────────────────────
    @PostMapping("/upload")
    public ResponseEntity<UploadResponse> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("applicationId") String applicationId
    ) {
        log.info("Uploading document: {} for applicationNumber={}",
                file.getOriginalFilename(), applicationId);

        String objectName = storageService.uploadMultipartFile(applicationId, file);

        String downloadUrl = storageService.generateDownloadUrl(objectName);

        return ResponseEntity.ok(new UploadResponse(
                objectName,
                file.getOriginalFilename(),
                file.getContentType(),
                file.getSize(),
                downloadUrl
        ));
    }

    // ── Generate pre-signed download URL ──────────────────────────────────────
    @GetMapping("/url")
    public ResponseEntity<String> getDownloadUrl(
            @RequestParam("objectName") String objectName
    ) {
        String url = storageService.generateDownloadUrl(objectName);
        return ResponseEntity.ok(url);
    }

    // ── Download file directly ─────────────────────────────────────────────────
    @GetMapping("/download")
    public ResponseEntity<InputStreamResource> download(
            @RequestParam("objectName") String objectName
    ) {
        InputStream stream = storageService.downloadFile(objectName);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + objectName + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new InputStreamResource(stream));
    }

    // ── DTO ────────────────────────────────────────────────────────────────────
    public record UploadResponse(
            String objectName,
            String originalFileName,
            String contentType,
            long size,
            String downloadUrl
    ) {}
}
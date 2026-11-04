// application/service/MultiFileUploadService.java
package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.application.port.out.SubmissionFileRepository;
import com.ethiopiaone.integration.domain.model.SubmissionFile;
import com.ethiopiaone.integration.infrastructure.storage.MinioProperties;
import com.ethiopiaone.integration.infrastructure.storage.MinioStorageService;
import com.ethiopiaone.integration.infrastructure.web.dto.multifile.MultiFileFileMetaResponse;
import com.ethiopiaone.integration.domain.exception.MultiFileErrorCode;
import com.ethiopiaone.integration.domain.exception.MultiFileException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Multi-file uploads for the citizen apply page.
 *
 * <p>One request carries every file the citizen picked for one form field. Each
 * file is validated, hashed (SHA-256, for duplicate detection), written to
 * MinIO under {@code applications/{submissionId}/} (matching single-file path) and
 * recorded in the upload ledger so the apply page can list and delete it before
 * the application is submitted.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MultiFileUploadService {

    private final MinioStorageService minioService;
    private final MinioProperties minioProperties;
    private final SubmissionFileRepository fileRepository;
    private final MultiFileUploadValidator validator;

    // ── Upload ────────────────────────────────────────────────────────────────

    @Transactional
    public List<MultiFileFileMetaResponse> uploadFiles(
            UUID submissionId,
            String fieldKey,
            List<MultipartFile> files,
            MultiFileLimits limits,
            String uploadedBy
    ) {
        String effectiveKey = (fieldKey != null && !fieldKey.isBlank()) ? fieldKey : "attachments";
        validator.validate(effectiveKey, files, limits);

        List<SubmissionFile> existing = fileRepository.findBySubmissionIdAndFieldKey(submissionId, effectiveKey);
        assertCapacity(existing, files, limits);

        List<SubmissionFile> pending = new ArrayList<>(files.size());
        Set<String> checksums = new HashSet<>();
        existing.forEach(file -> checksums.add(file.checksumSha256()));

        for (MultipartFile file : files) {
            byte[] content = readBytes(file);
            String checksum = sha256Hex(content);
            if (!checksums.add(checksum)) {
                throw new MultiFileException(
                        "The file \"" + displayName(file) + "\" is already attached to this field.",
                        MultiFileErrorCode.DUPLICATE_FILE);
            }

            String originalName = displayName(file);
            String storedName = objectName(submissionId, effectiveKey, originalName);
            String contentType = contentTypeOf(file);

            minioService.uploadFile(storedName, new ByteArrayInputStream(content), content.length, contentType);

            pending.add(new SubmissionFile(
                    UUID.randomUUID(),
                    submissionId,
                    effectiveKey,
                    originalName,
                    storedName,
                    contentType,
                    content.length,
                    checksum,
                    uploadedBy,
                    LocalDateTime.now()
            ));
        }

        List<MultiFileFileMetaResponse> saved = fileRepository.saveAll(pending)
                .stream()
                .map(this::toResponse)
                .toList();

        log.info("Multi-file upload submissionId={} fieldKey={} files={} user={}",
                submissionId, effectiveKey, saved.size(), uploadedBy);
        return saved;
    }

    // ── List ──────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<MultiFileFileMetaResponse> listFiles(UUID submissionId, String fieldKey) {
        List<SubmissionFile> files = (fieldKey == null || fieldKey.isBlank())
                ? fileRepository.findBySubmissionId(submissionId)
                : fileRepository.findBySubmissionIdAndFieldKey(submissionId, fieldKey);
        return files.stream().map(this::toResponse).toList();
    }

    // ── Delete ────────────────────────────────────────────────────────────────

    @Transactional
    public void deleteFile(UUID submissionId, UUID fileId, String deletedBy) {
        SubmissionFile file = fileRepository.findById(fileId)
                .filter(candidate -> candidate.submissionId().equals(submissionId))
                .filter(candidate -> candidate.uploadedBy().equals(deletedBy))
                .orElseThrow(() -> new MultiFileException(
                        "No uploaded file " + fileId + " on this submission, or you are not the owner.",
                        MultiFileErrorCode.FILE_NOT_FOUND));

        minioService.deleteFile(file.storedName());
        fileRepository.deleteById(fileId);
        log.info("Multi-file delete submissionId={} fileId={} user={}", submissionId, fileId, deletedBy);
    }

    // ── Download ──────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public SubmissionFile getFileMetadata(UUID submissionId, UUID fileId, String requester) {
        return fileRepository.findById(fileId)
                .filter(candidate -> candidate.submissionId().equals(submissionId))
                .filter(candidate -> candidate.uploadedBy() == null || candidate.uploadedBy().equals(requester))
                .orElseThrow(() -> new MultiFileException(
                        "No uploaded file " + fileId + " on this submission, or you are not the owner.",
                        MultiFileErrorCode.FILE_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public InputStream downloadFile(UUID submissionId, UUID fileId, String requester) {
        SubmissionFile file = getFileMetadata(submissionId, fileId, requester);
        try {
            return minioService.downloadFile(file.storedName());
        } catch (RuntimeException ex) {
            throw new MultiFileException(
                    "Could not read the file \"" + file.originalName() + "\".",
                    MultiFileErrorCode.STORAGE_FAILURE, ex);
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /** Per-field totals, counting what is already stored for the field. */
    private void assertCapacity(List<SubmissionFile> existing, List<MultipartFile> incoming, MultiFileLimits limits) {
        if (existing.size() + incoming.size() > limits.maxFiles()) {
            throw new MultiFileException(
                    "This field already holds " + existing.size() + " file(s); at most "
                            + limits.maxFiles() + " are allowed.",
                    MultiFileErrorCode.TOO_MANY_FILES);
        }
        long stored = existing.stream().mapToLong(SubmissionFile::sizeBytes).sum();
        long incomingSize = incoming.stream().mapToLong(MultipartFile::getSize).sum();
        if (stored + incomingSize > limits.maxTotalSizeBytes()) {
            throw new MultiFileException(
                    "This field already holds " + (stored / (1024L * 1024L)) + " MB; the new files would exceed the "
                            + (limits.maxTotalSizeBytes() / (1024L * 1024L)) + " MB limit.",
                    MultiFileErrorCode.TOTAL_SIZE_EXCEEDED);
        }
    }

    private MultiFileFileMetaResponse toResponse(SubmissionFile file) {
        return new MultiFileFileMetaResponse(
                file.id().toString(),
                file.fieldKey(),
                file.originalName(),
                file.storedName(),
                file.mimeType(),
                file.sizeBytes(),
                file.checksumSha256(),
                minioProperties.getCitizenDocsBucket(),
                downloadUrl(file.storedName())
        );
    }

    /**
     * Browser-facing URL of the stored object. Reuses the single-file storage path/bucket naming.
     */
    private String downloadUrl(String storedName) {
        String endpoint = minioProperties.getPublicEndpoint();
        String base = endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
        return base + "/" + minioProperties.getCitizenDocsBucket() + "/" + storedName;
    }

    private static String objectName(UUID submissionId, String fieldKey, String originalName) {
        return "applications/" + submissionId
                + "/" + UUID.randomUUID() + "-" + sanitizeSegment(originalName);
    }

    /** Keeps one path segment usable as an object key and as a URL segment. */
    private static String sanitizeSegment(String value) {
        if (value == null || value.isBlank()) {
            return "unknown";
        }
        String cleaned = value
                .replaceAll("[\\\\/]+", "_")
                .replaceAll("\\s+", "_")
                .replaceAll("[^A-Za-z0-9._-]", "_")
                .replaceAll("^\\.+", "")
                .trim();
        return cleaned.isEmpty() ? "file" : cleaned;
    }

    private static String displayName(MultipartFile file) {
        String name = file.getOriginalFilename();
        return name == null || name.isBlank() ? "unnamed" : name;
    }

    private static String contentTypeOf(MultipartFile file) {
        String type = file.getContentType();
        if (type == null || type.isBlank()) {
            return "application/octet-stream";
        }
        return type.toLowerCase(Locale.ROOT);
    }

    private static byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new MultiFileException(
                    "Could not read the file \"" + displayName(file) + "\".",
                    MultiFileErrorCode.FILE_EMPTY, ex);
        }
    }

    private static String sha256Hex(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable in this JVM", ex);
        }
    }
}

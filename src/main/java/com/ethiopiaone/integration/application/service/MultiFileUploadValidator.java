// application/service/MultiFileUploadValidator.java
package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.infrastructure.web.exception.MultiFileErrorCode;
import com.ethiopiaone.integration.infrastructure.web.exception.MultiFileException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Count, size and media-type checks for one multi-file upload batch.
 *
 * <p>Content checksums (and therefore duplicate detection) need the bytes, so
 * they happen in {@link MultiFileUploadService} where the bytes are read once
 * anyway.</p>
 */
@Slf4j
@Component
public class MultiFileUploadValidator {

    public void validate(String fieldKey, List<MultipartFile> files, MultiFileLimits limits) {
        if (fieldKey == null || fieldKey.isBlank()) {
            throw new MultiFileException(
                    "A form field key is required to attach files.",
                    MultiFileErrorCode.INVALID_FIELD_KEY);
        }
        if (files == null || files.isEmpty()) {
            throw new MultiFileException(
                    "At least one file must be provided.",
                    MultiFileErrorCode.FILE_EMPTY);
        }
        if (files.size() > limits.maxFiles()) {
            throw new MultiFileException(
                    "Too many files: " + files.size() + " sent, at most " + limits.maxFiles()
                            + " are allowed for this field.",
                    MultiFileErrorCode.TOO_MANY_FILES);
        }

        long batchSize = 0;
        for (MultipartFile file : files) {
            String name = displayName(file);
            if (file == null || file.isEmpty()) {
                throw new MultiFileException(
                        "The file \"" + name + "\" is empty.",
                        MultiFileErrorCode.FILE_EMPTY);
            }
            if (file.getSize() > limits.maxFileSizeBytes()) {
                throw new MultiFileException(
                        "The file \"" + name + "\" is larger than the "
                                + megabytes(limits.maxFileSizeBytes()) + " MB limit.",
                        MultiFileErrorCode.FILE_TOO_LARGE);
            }
            batchSize += file.getSize();
            assertAcceptedType(name, file.getContentType(), limits);
        }

        if (batchSize > limits.maxTotalSizeBytes()) {
            throw new MultiFileException(
                    "The upload is " + megabytes(batchSize) + " MB, larger than the "
                            + megabytes(limits.maxTotalSizeBytes()) + " MB limit for this field.",
                    MultiFileErrorCode.TOTAL_SIZE_EXCEEDED);
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void assertAcceptedType(String name, String contentType, MultiFileLimits limits) {
        List<String> accepted = limits.acceptedMimeTypes();
        if (accepted.isEmpty()) {
            return;
        }
        String actual = contentType == null ? "" : contentType.toLowerCase();
        String extension = extensionOf(name);
        for (String rule : accepted) {
            if (rule.equals("*/*") || rule.equals(actual)) {
                return;
            }
            // ".pdf" / ".docx" style rules (what an <input accept> usually holds)
            if (rule.startsWith(".") && rule.equals(extension)) {
                return;
            }
            // "image/*" style wildcards
            if (rule.endsWith("/*")) {
                String prefix = rule.substring(0, rule.length() - 1);
                if (actual.startsWith(prefix)) {
                    return;
                }
            }
        }
        throw new MultiFileException(
                "The file \"" + name + "\" has a type (" + actual
                        + ") this field does not accept. Allowed: " + String.join(", ", accepted) + ".",
                MultiFileErrorCode.INVALID_FILE_TYPE);
    }

    /** Lower-case suffix including the dot, or "" when the name has none. */
    private static String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 || dot == name.length() - 1 ? "" : name.substring(dot).toLowerCase();
    }

    private static String displayName(MultipartFile file) {
        if (file == null) {
            return "unknown";
        }
        String name = file.getOriginalFilename();
        return name == null || name.isBlank() ? "unnamed" : name;
    }

    private static long megabytes(long bytes) {
        return Math.max(1L, bytes / (1024L * 1024L));
    }
}

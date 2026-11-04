// application/service/MultiFileUploadValidator.java
package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.domain.exception.FileValidationError;
import com.ethiopiaone.integration.domain.exception.MultiFileErrorCode;
import com.ethiopiaone.integration.domain.exception.MultiFileException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Count, size and media-type checks for one multi-file upload batch.
 *
 * <p>Allowed file types: PDF, PNG, JPG/JPEG verified via magic numbers.
 * Per-file and total size limits and max file counts come from configuration.</p>
 */
@Slf4j
@Component
public class MultiFileUploadValidator {

    private static final List<Signature> SIGNATURES = List.of(
            new Signature(new byte[]{0x25, 0x50, 0x44, 0x46}, "application/pdf"),
            new Signature(new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a}, "image/png"),
            new Signature(new byte[]{(byte) 0xff, (byte) 0xd8, (byte) 0xff}, "image/jpeg")
    );

    private record Signature(byte[] magic, String mimeType) {}

    public void validate(String fieldKey, List<MultipartFile> files, MultiFileLimits limits) {
        if (files == null || files.isEmpty()) {
            throw new MultiFileException(
                    "At least one file must be provided.",
                    MultiFileErrorCode.FILE_EMPTY);
        }
        if (files.size() > limits.maxFiles()) {
            String msg = "Too many files: " + files.size() + " sent, at most " + limits.maxFiles()
                    + " are allowed for this field.";
            throw new MultiFileException(
                    msg,
                    MultiFileErrorCode.TOO_MANY_FILES,
                    List.of(new FileValidationError("files", msg, MultiFileErrorCode.TOO_MANY_FILES.getCode())));
        }

        List<FileValidationError> fileErrors = new ArrayList<>();
        long batchSize = 0;

        for (MultipartFile file : files) {
            String name = displayName(file);
            if (file == null || file.isEmpty()) {
                fileErrors.add(new FileValidationError(
                        name,
                        "The file \"" + name + "\" is empty.",
                        MultiFileErrorCode.FILE_EMPTY.getCode()));
                continue;
            }

            if (file.getSize() > limits.maxFileSizeBytes()) {
                fileErrors.add(new FileValidationError(
                        name,
                        "The file \"" + name + "\" is larger than the "
                                + megabytes(limits.maxFileSizeBytes()) + " MB limit.",
                        MultiFileErrorCode.FILE_TOO_LARGE.getCode()));
            }
            batchSize += file.getSize();

            String typeError = validateFileType(name, file.getContentType(), limits, file);
            if (typeError != null) {
                fileErrors.add(new FileValidationError(
                        name,
                        typeError,
                        MultiFileErrorCode.INVALID_FILE_TYPE.getCode()));
            }
        }

        if (!fileErrors.isEmpty()) {
            MultiFileErrorCode primaryCode = fileErrors.stream()
                    .anyMatch(e -> MultiFileErrorCode.FILE_TOO_LARGE.getCode().equals(e.code()))
                    ? MultiFileErrorCode.FILE_TOO_LARGE
                    : MultiFileErrorCode.INVALID_FILE_TYPE;
            throw new MultiFileException(
                    "File validation failed: " + fileErrors.get(0).error(),
                    primaryCode,
                    fileErrors);
        }

        if (batchSize > limits.maxTotalSizeBytes()) {
            String msg = "The upload is " + megabytes(batchSize) + " MB, larger than the "
                    + megabytes(limits.maxTotalSizeBytes()) + " MB limit for this field.";
            throw new MultiFileException(
                    msg,
                    MultiFileErrorCode.TOTAL_SIZE_EXCEEDED,
                    List.of(new FileValidationError("batch", msg, MultiFileErrorCode.TOTAL_SIZE_EXCEEDED.getCode())));
        }
    }

    private String validateFileType(String name, String contentType, MultiFileLimits limits, MultipartFile file) {
        List<String> accepted = limits.acceptedMimeTypes();
        if (accepted == null || accepted.isEmpty()) {
            accepted = List.of("application/pdf", "image/png", "image/jpeg", "image/jpg");
        }

        String detected = detectContentType(file);
        String actual = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        String extension = extensionOf(name);

        if (detected != null) {
            if (isAllowed(detected, accepted, extension)) {
                return null;
            }
            return "The file \"" + name + "\" is not an allowed type (detected " + detected + "). Allowed: "
                    + String.join(", ", accepted) + ".";
        }

        boolean extensionAllowed = false;
        for (String rule : accepted) {
            if (rule.equals("*/*")) {
                return "The file \"" + name + "\" has an unrecognised type (client header: " + actual + ").";
            }
            if (rule.startsWith(".") && rule.equals(extension)) {
                extensionAllowed = true;
            }
        }
        if (extensionAllowed) {
            return null;
        }

        return "The file \"" + name + "\" has a type (" + actual + ") this field does not accept. Allowed: "
                + String.join(", ", accepted) + ".";
    }

    private static boolean isAllowed(String detected, List<String> accepted, String extension) {
        String detectedExt = extensionOfMime(detected);
        for (String rule : accepted) {
            if (rule.equals("*/*")) {
                return true;
            }
            if (rule.equalsIgnoreCase(detected)) {
                return true;
            }
            if (detected.equals("image/jpeg") && (rule.equalsIgnoreCase("image/jpg") || rule.equalsIgnoreCase(".jpg") || rule.equalsIgnoreCase(".jpeg"))) {
                return true;
            }
            if (rule.endsWith("/*")) {
                String prefix = rule.substring(0, rule.length() - 1);
                if (detected.startsWith(prefix)) {
                    return true;
                }
            }
            if (rule.startsWith(".") && rule.equalsIgnoreCase(detectedExt)) {
                return true;
            }
            if (rule.startsWith(".") && rule.equalsIgnoreCase(extension)) {
                return true;
            }
        }
        return false;
    }

    private static String detectContentType(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            byte[] header = in.readNBytes(16);
            for (Signature sig : SIGNATURES) {
                if (startsWith(header, sig.magic())) {
                    return sig.mimeType();
                }
            }
        } catch (IOException e) {
            log.warn("Could not read file bytes for type check: {}", e.getMessage());
        }
        return null;
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static String extensionOfMime(String mime) {
        return switch (mime) {
            case "application/pdf" -> ".pdf";
            case "image/png" -> ".png";
            case "image/jpeg", "image/jpg" -> ".jpg";
            default -> "";
        };
    }

    private static String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return "";
        }
        return name.substring(dot).toLowerCase(Locale.ROOT);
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

// application/service/MultiFileLimits.java
package com.ethiopiaone.integration.application.service;

import java.util.Arrays;
import java.util.List;

/**
 * Effective limits for one multi-file upload request.
 *
 * <p>Config properties set the platform defaults/ceilings. If a schema requests
 * tighter limits, they are respected; otherwise the configured defaults apply.</p>
 *
 * @param maxFiles           how many files one field may hold in total
 * @param maxFileSizeBytes   largest single file
 * @param maxTotalSizeBytes  largest total for the field (existing + new)
 * @param acceptedMimeTypes  allowed media types
 */
public record MultiFileLimits(
        int maxFiles,
        long maxFileSizeBytes,
        long maxTotalSizeBytes,
        List<String> acceptedMimeTypes
) {

    private static final long MB = 1024L * 1024L;

    public static MultiFileLimits fromProperties(MultiFileProperties properties) {
        return resolve(properties, null, null, null, null);
    }

    public static MultiFileLimits resolve(
            MultiFileProperties properties,
            Integer maxFiles,
            Integer maxFileSizeMb,
            Integer maxTotalSizeMb,
            String accept
    ) {
        int fallbackFiles = properties != null ? properties.getMaxFiles() : 10;
        long fallbackPerFile = properties != null && properties.getMaxFileSize() != null
                ? properties.getMaxFileSize().toBytes()
                : 10 * MB;
        long fallbackTotal = properties != null && properties.getMaxTotalSize() != null
                ? properties.getMaxTotalSize().toBytes()
                : 20 * MB;
        List<String> defaultTypes = properties != null && properties.getAllowedTypes() != null
                ? properties.getAllowedTypes()
                : List.of("application/pdf", "image/png", "image/jpeg", "image/jpg");

        int files = (maxFiles != null && maxFiles > 0) ? Math.min(maxFiles, fallbackFiles) : fallbackFiles;
        long perFile = (maxFileSizeMb != null && maxFileSizeMb > 0) ? Math.min(maxFileSizeMb * MB, fallbackPerFile) : fallbackPerFile;
        long total = (maxTotalSizeMb != null && maxTotalSizeMb > 0) ? Math.min(maxTotalSizeMb * MB, fallbackTotal) : fallbackTotal;
        total = Math.max(total, perFile);

        List<String> accepted = (accept != null && !accept.isBlank())
                ? parseAccept(accept)
                : defaultTypes;

        return new MultiFileLimits(files, perFile, total, accepted);
    }

    private static List<String> parseAccept(String accept) {
        if (accept == null || accept.isBlank()) {
            return List.of();
        }
        return Arrays.stream(accept.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(String::toLowerCase)
                .toList();
    }
}

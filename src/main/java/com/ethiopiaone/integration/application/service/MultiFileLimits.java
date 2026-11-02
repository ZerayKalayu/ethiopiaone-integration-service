// application/service/MultiFileLimits.java
package com.ethiopiaone.integration.application.service;

import java.util.Arrays;
import java.util.List;

/**
 * Effective limits for one multi-file upload request.
 *
 * <p>The citizen form schema may ask for tighter limits (a field that takes two
 * PDFs, a field that takes one photo); whatever it asks for is clamped here so
 * a hand-edited schema cannot open the API up to a request larger than the edge
 * proxy accepts. Defaults apply when the caller sends nothing.</p>
 *
 * @param maxFiles           how many files one field may hold in total
 * @param maxFileSizeBytes   largest single file
 * @param maxTotalSizeBytes  largest total for the field (existing + new)
 * @param acceptedMimeTypes  allowed media types; empty means "anything"
 */
public record MultiFileLimits(
        int maxFiles,
        long maxFileSizeBytes,
        long maxTotalSizeBytes,
        List<String> acceptedMimeTypes
) {

    private static final long MB = 1024L * 1024L;

    public static final int DEFAULT_MAX_FILES = 10;
    public static final int DEFAULT_MAX_FILE_SIZE_MB = 10;
    public static final int DEFAULT_MAX_TOTAL_SIZE_MB = 20;

    /** Ceilings the schema cannot raise. The edge proxy caps a request at 25 MB. */
    public static final int HARD_MAX_FILES = 20;
    public static final int HARD_MAX_FILE_SIZE_MB = 25;
    public static final int HARD_MAX_TOTAL_SIZE_MB = 25;

    public static MultiFileLimits resolve(
            Integer maxFiles,
            Integer maxFileSizeMb,
            Integer maxTotalSizeMb,
            String accept
    ) {
        int files = clamp(maxFiles, DEFAULT_MAX_FILES, HARD_MAX_FILES);
        int perFileMb = clamp(maxFileSizeMb, DEFAULT_MAX_FILE_SIZE_MB, HARD_MAX_FILE_SIZE_MB);
        int totalMb = clamp(maxTotalSizeMb, DEFAULT_MAX_TOTAL_SIZE_MB, HARD_MAX_TOTAL_SIZE_MB);
        // A total below the per-file limit would reject a single legal file.
        totalMb = Math.max(totalMb, perFileMb);
        return new MultiFileLimits(
                files,
                perFileMb * MB,
                totalMb * MB,
                parseAccept(accept)
        );
    }

    private static int clamp(Integer requested, int fallback, int ceiling) {
        if (requested == null || requested <= 0) {
            return fallback;
        }
        return Math.min(requested, ceiling);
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

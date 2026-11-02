// infrastructure/web/dto/multifile/ListMultiFileFileMetaResponse.java
package com.ethiopiaone.integration.infrastructure.web.dto.multifile;

import java.util.List;

/** {@code GET /api/v2/submissions/{submissionId}/files} response. */
public record ListMultiFileFileMetaResponse(List<MultiFileFileMetaResponse> files) {}

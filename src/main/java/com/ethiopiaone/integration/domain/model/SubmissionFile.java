// domain/model/SubmissionFile.java
package com.ethiopiaone.integration.domain.model;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * One file attached to one form field of one citizen application
 * ("submission") through the multi-file upload API.
 *
 * <p>This is the <em>upload ledger</em>: it records what the citizen put in
 * MinIO and under which form field, so the apply page can list and delete
 * files before the application is submitted. On submit the same references
 * travel in the payload's {@code uploadedDocuments} list and become rows in
 * {@code uploaded_documents}, which is what the reviewer screens read. Keeping
 * the two apart means an abandoned draft never shows up as a submitted
 * document.</p>
 *
 * <p>{@code submissionId} is the client-generated application UUID
 * ({@code citizen_applications.application_id}), so files can be uploaded
 * before the application row exists.</p>
 */
public record SubmissionFile(
        UUID id,
        UUID submissionId,
        String fieldKey,
        String originalName,
        String storedName,
        String mimeType,
        long sizeBytes,
        String checksumSha256,
        String uploadedBy,
        LocalDateTime createdAt
) {}

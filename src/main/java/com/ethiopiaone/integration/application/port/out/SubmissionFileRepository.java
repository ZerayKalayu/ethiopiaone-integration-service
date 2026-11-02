// application/port/out/SubmissionFileRepository.java
package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.SubmissionFile;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistence port for the multi-file upload ledger ({@code submission_file_multi}). */
public interface SubmissionFileRepository {

    List<SubmissionFile> saveAll(List<SubmissionFile> files);

    Optional<SubmissionFile> findById(UUID id);

    List<SubmissionFile> findBySubmissionId(UUID submissionId);

    List<SubmissionFile> findBySubmissionIdAndFieldKey(UUID submissionId, String fieldKey);

    void deleteById(UUID id);
}

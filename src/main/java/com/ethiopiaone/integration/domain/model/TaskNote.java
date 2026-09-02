package com.ethiopiaone.integration.domain.model;

import com.ethiopiaone.integration.domain.enums.NoteType;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A threaded comment or correction request attached to a citizen application.
 * Supports the officer -> citizen correction loop: an officer requests a
 * correction (CORRECTION_REQUEST), the citizen resubmits (RESUBMISSION), and
 * any party can leave a plain COMMENT.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskNote {

    private UUID id;
    private UUID applicationId;
    private UUID workflowTaskId;

    private String author;
    private String authorRole;
    private String body;
    private NoteType noteType;
    private WorkflowStep correctionStep;
    private LocalDateTime createdAt;
}

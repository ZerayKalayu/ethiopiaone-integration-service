package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

import com.ethiopiaone.integration.domain.enums.NoteType;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;

import java.time.LocalDateTime;
import java.util.UUID;

public record TaskNoteResponse(
        UUID id,
        UUID applicationId,
        UUID workflowTaskId,
        String author,
        String authorRole,
        String body,
        NoteType noteType,
        WorkflowStep correctionStep,
        LocalDateTime createdAt
) {
}

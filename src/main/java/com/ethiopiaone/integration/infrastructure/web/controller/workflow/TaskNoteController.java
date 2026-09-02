package com.ethiopiaone.integration.infrastructure.web.controller.workflow;

import com.ethiopiaone.integration.application.service.workflow.TaskNoteService;
import com.ethiopiaone.integration.domain.enums.NoteType;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;
import com.ethiopiaone.integration.domain.exception.CitizenApplicationNotFoundException;
import com.ethiopiaone.integration.domain.model.TaskNote;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.TaskNoteResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Threaded comment / correction conversation endpoints on an application.
 * Officials read the thread and post comments; the correction loop's notes
 * (CORRECTION_REQUEST / RESUBMISSION) are recorded here and by the task
 * completion path.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/workflows/applications/{applicationNumber}/notes")
@RequiredArgsConstructor
public class TaskNoteController {

    private final TaskNoteService taskNoteService;

    @GetMapping
    public ResponseEntity<List<TaskNoteResponse>> list(
            @PathVariable String applicationNumber
    ) {
        // resolve applicationId from the number via the underlying service lookup
        List<TaskNote> notes = taskNoteService.listNotesForApplicationNumber(applicationNumber);
        return ResponseEntity.ok(toResponses(notes));
    }

    @PostMapping
    public ResponseEntity<TaskNoteResponse> addComment(
            @PathVariable String applicationNumber,
            @Valid @RequestBody AddNoteRequest request
    ) {
        log.info("Adding comment on application {} by {}",
                applicationNumber, request.author());

        TaskNote note = taskNoteService.addComment(
                applicationNumber,
                request.author(),
                request.authorRole(),
                request.body()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(note));
    }

    private List<TaskNoteResponse> toResponses(List<TaskNote> notes) {
        return notes.stream().map(this::toResponse).toList();
    }

    private TaskNoteResponse toResponse(TaskNote note) {
        return new TaskNoteResponse(
                note.getId(),
                note.getApplicationId(),
                note.getWorkflowTaskId(),
                note.getAuthor(),
                note.getAuthorRole(),
                note.getBody(),
                note.getNoteType(),
                note.getCorrectionStep(),
                note.getCreatedAt()
        );
    }

    public record AddNoteRequest(
            @NotBlank String author,
            String authorRole,
            @NotBlank String body
    ) {
    }
}

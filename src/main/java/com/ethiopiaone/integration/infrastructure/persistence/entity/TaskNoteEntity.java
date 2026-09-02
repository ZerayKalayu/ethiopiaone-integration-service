package com.ethiopiaone.integration.infrastructure.persistence.entity;

import com.ethiopiaone.integration.domain.enums.NoteType;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "task_note",
        indexes = {
                @Index(name = "idx_task_note_application", columnList = "application_id, created_at"),
                @Index(name = "idx_task_note_task", columnList = "workflow_task_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskNoteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "application_id", nullable = false)
    private UUID applicationId;

    @Column(name = "workflow_task_id")
    private UUID workflowTaskId;

    @Column(name = "author", nullable = false, length = 255)
    private String author;

    @Column(name = "author_role", length = 50)
    private String authorRole;

    @Column(name = "body", nullable = false, columnDefinition = "TEXT")
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(name = "note_type", nullable = false, length = 30)
    private NoteType noteType;

    @Enumerated(EnumType.STRING)
    @Column(name = "correction_step", length = 50)
    private WorkflowStep correctionStep;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}

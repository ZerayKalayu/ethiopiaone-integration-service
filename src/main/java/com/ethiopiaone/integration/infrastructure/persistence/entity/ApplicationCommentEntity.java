package com.ethiopiaone.integration.infrastructure.persistence.entity;

import com.ethiopiaone.integration.domain.model.ApplicationComment;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "application_comment")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationCommentEntity {
    @Id
    private UUID id;

    @Column(name = "application_id", nullable = false)
    private UUID applicationId;

    @Column(name = "task_id")
    private UUID taskId;

    @Column(name = "author_id", nullable = false)
    private String authorId;

    @Column(name = "author_role", nullable = false)
    private String authorRole;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ApplicationComment.Visibility visibility;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ApplicationComment.Type type;

    @Column(nullable = false, columnDefinition = "text")
    private String body;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}

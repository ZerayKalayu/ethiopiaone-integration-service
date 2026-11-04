package com.ethiopiaone.integration.infrastructure.web.dto.feedback;

import com.ethiopiaone.integration.domain.model.ApplicationComment;
import java.time.LocalDateTime;
import java.util.UUID;

public class ApplicationCommentDto {
    public UUID id;
    public UUID applicationId;
    public UUID taskId;
    public String authorId;
    public String authorRole;
    public ApplicationComment.Visibility visibility;
    public ApplicationComment.Type type;
    public String body;
    public LocalDateTime createdAt;
}

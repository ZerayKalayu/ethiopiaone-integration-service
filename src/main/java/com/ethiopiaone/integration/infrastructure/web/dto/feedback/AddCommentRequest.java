package com.ethiopiaone.integration.infrastructure.web.dto.feedback;

import com.ethiopiaone.integration.domain.model.ApplicationComment;

public class AddCommentRequest {
    public String body;
    public ApplicationComment.Visibility visibility;
    public ApplicationComment.Type type;
}

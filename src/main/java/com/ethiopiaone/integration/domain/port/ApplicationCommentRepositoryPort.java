package com.ethiopiaone.integration.domain.port;

import com.ethiopiaone.integration.domain.model.ApplicationComment;

import java.util.List;
import java.util.UUID;

public interface ApplicationCommentRepositoryPort {
    ApplicationComment save(ApplicationComment comment);
    List<ApplicationComment> findByApplicationId(UUID applicationId);
    List<ApplicationComment> findByApplicationIdVisibleToCitizen(UUID applicationId);
}

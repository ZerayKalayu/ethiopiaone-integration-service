package com.ethiopiaone.integration.infrastructure.web.dto.feedback;

import com.ethiopiaone.integration.domain.model.InfoRequest;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class InfoRequestDto {
    public UUID id;
    public UUID applicationId;
    public UUID taskId;
    public String requestedBy;
    public InfoRequest.Status status;
    public LocalDateTime dueDate;
    public LocalDateTime createdAt;
    public LocalDateTime fulfilledAt;
    public List<InfoRequestItemDto> items;
}

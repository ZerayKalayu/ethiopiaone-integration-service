package com.ethiopiaone.integration.infrastructure.web.dto.feedback;

import java.time.LocalDateTime;
import java.util.List;

public class CreateInfoRequest {
    public List<InfoRequestItemRequest> items;
    public LocalDateTime dueDate;
}

package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

public record TaskDto(
        long userTaskKey,
        String name,
        String elementId,
        long processInstanceKey,
        String bpmnProcessId,
        String assignee,
        String state
) {}

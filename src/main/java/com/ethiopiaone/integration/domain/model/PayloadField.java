package com.ethiopiaone.integration.domain.model;

public record PayloadField(
        String name,
        String type,
        String label,
        boolean required
) {}

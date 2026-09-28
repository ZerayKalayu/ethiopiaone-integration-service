// infrastructure/web/dto/dashboard/CountByValue.java
package com.ethiopiaone.integration.infrastructure.web.dto.dashboard;

// Generic key/count pair returned by aggregate projections
// (status distribution, per-service counts, per-role counts, etc.)
public record CountByValue(
        String label,
        long count
) {}

// infrastructure/web/dto/dashboard/ApplicationVolumePoint.java
package com.ethiopiaone.integration.infrastructure.web.dto.dashboard;

import java.time.LocalDate;

// One point on the "applications per day" time series
public record ApplicationVolumePoint(
        LocalDate date,
        long count
) {}

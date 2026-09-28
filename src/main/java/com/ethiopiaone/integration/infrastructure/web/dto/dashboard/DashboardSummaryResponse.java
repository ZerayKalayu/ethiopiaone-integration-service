// infrastructure/web/dto/dashboard/DashboardSummaryResponse.java
package com.ethiopiaone.integration.infrastructure.web.dto.dashboard;

import java.util.List;

// Aggregate analytics for the admin Applications Dashboard.
public record DashboardSummaryResponse(
        // ---- Application lifecycle ----
        long totalApplications,
        long receivedApplications,
        long underReviewApplications,
        long informationRequestedApplications,
        long approvedApplications,
        long rejectedApplications,
        long completedApplications,
        // ---- Workload ----
        long openTasks,        // unclaimed (state = CREATED)
        long assignedTasks,    // claimed (state = ASSIGNED)
        long completedTasks,
        // ---- Distributions ----
List<CountByValue> applicationsByStatus,
        List<CountByValue> applicationsByService,
        List<CountByValue> tasksByRole,
        List<ApplicationVolumePoint> applicationsByDay,   // last 30 days
        Double avgProcessingDays
) {}

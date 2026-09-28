// application/service/workflow/DashboardService.java
package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowTaskState;
import com.ethiopiaone.integration.infrastructure.persistence.repository.CitizenApplicationJpaRepository;
import com.ethiopiaone.integration.infrastructure.persistence.repository.WorkflowTaskJpaRepository;
import com.ethiopiaone.integration.infrastructure.persistence.repository.projection.LabelCount;
import com.ethiopiaone.integration.infrastructure.web.dto.dashboard.ApplicationVolumePoint;
import com.ethiopiaone.integration.infrastructure.web.dto.dashboard.CountByValue;
import com.ethiopiaone.integration.infrastructure.web.dto.dashboard.DashboardSummaryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Read-only aggregate analytics backing the admin Applications Dashboard.
 * Built entirely on existing tables; no schema changes required.
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private static final int VOLUME_DAYS = 30;
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;

    private final CitizenApplicationJpaRepository applicationJpa;
    private final WorkflowTaskJpaRepository taskJpa;

    @Transactional(readOnly = true)
    public DashboardSummaryResponse summary() {
        long total = applicationJpa.countAllApplications();

        List<CountByValue> byStatus =
                toCountByValue(applicationJpa.aggregateByStatus());
        List<CountByValue> byService =
                toCountByValue(applicationJpa.aggregateByServiceName());
        List<CountByValue> byRole =
                toCountByValue(taskJpa.aggregateOpenByRole());
        List<ApplicationVolumePoint> byDay = volumeLast30Days();

        // Backfill every status so the frontend can render a stable grid
        long received = statusCount(byStatus, ApplicationStatus.RECEIVED);
        long reviewing = statusCount(byStatus, ApplicationStatus.UNDER_REVIEW);
        long info = statusCount(byStatus, ApplicationStatus.INFORMATION_REQUESTED);
        long approved = statusCount(byStatus, ApplicationStatus.APPROVED);
        long rejected = statusCount(byStatus, ApplicationStatus.REJECTED);
        long completed = statusCount(byStatus, ApplicationStatus.COMPLETED);

        long open = taskJpa.countByState(WorkflowTaskState.CREATED);
        long assigned = taskJpa.countByState(WorkflowTaskState.ASSIGNED);
        long done = taskJpa.countByState(WorkflowTaskState.COMPLETED);

        return new DashboardSummaryResponse(
                total,
                received,
                reviewing,
                info,
                approved,
                rejected,
                completed,
                open,
                assigned,
                done,
                byStatus,
                byService,
                byRole,
                byDay,
                applicationJpa.averageProcessingDays()
        );
    }

    private List<ApplicationVolumePoint> volumeLast30Days() {
        // Build a continuous ordered series; missing days default to zero.
        List<LabelCount> raw = applicationJpa.aggregateBySubmissionDate();
        java.util.Map<String, Long> byDay = new java.util.HashMap<>();
        for (LabelCount row : raw) {
            byDay.put(row.getLabel(), row.getCount());
        }
        List<ApplicationVolumePoint> points = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = VOLUME_DAYS - 1; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            String key = day.format(DAY_FORMAT);
            points.add(new ApplicationVolumePoint(day, byDay.getOrDefault(key, 0L)));
        }
        return points;
    }

    private static long statusCount(List<CountByValue> rows, ApplicationStatus status) {
        return rows.stream()
                .filter(r -> status.name().equals(r.label()))
                .findFirst()
                .map(CountByValue::count)
                .orElse(0L);
    }

    private static List<CountByValue> toCountByValue(List<LabelCount> rows) {
        if (rows == null) {
            return java.util.List.of();
        }
        return rows.stream()
                .map(r -> new CountByValue(r.getLabel(), r.getCount()))
                .toList();
    }
}

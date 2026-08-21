package com.ethiopiaone.integration.infrastructure.persistence.entity;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowOutcome;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "citizen_application_status_histories",
        indexes = {
                @Index(
                        name = "idx_status_history_application_id",
                        columnList = "application_id"
                ),
                @Index(
                        name = "idx_status_history_status_date",
                        columnList = "status_date_time"
                )
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CitizenApplicationStatusHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "history_id", nullable = false, updatable = false)
    private UUID historyId;


    @Column(name = "citizen_application_id", nullable = false)
    private UUID citizenApplicationId;


    @Enumerated(EnumType.STRING)
    @Column(
            name = "application_status",
            nullable = false,
            length = 50
    )
    private ApplicationStatus applicationStatus;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "workflow_step",
            nullable = false,
            length = 50
    )
    private WorkflowStep workflowStep;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "workflow_outcome",
            nullable = false,
            length = 30
    )
    private WorkflowOutcome workflowOutcome;

    @Column(
            name = "status_date_time",
            nullable = false
    )
    private LocalDateTime statusDateTime;


    /**
     * User/system that changed the applicationStatus.
     *
     * Examples:
     * - citizen
     * - admin_user_123
     * - immigration-service
     */
    @Column(
            name = "changed_by",
            nullable = false,
            length = 100
    )
    private String changedBy;


    @Column(
            name = "remarks",
            columnDefinition = "TEXT"
    )
    private String remarks;
}
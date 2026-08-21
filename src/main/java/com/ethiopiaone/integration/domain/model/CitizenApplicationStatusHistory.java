package com.ethiopiaone.integration.domain.model;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowOutcome;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CitizenApplicationStatusHistory {

    private UUID historyId;

    private UUID citizenApplicationId;

    /**
     * Status at this point in time.
     */
    private ApplicationStatus applicationStatus;
    private WorkflowStep workflowStep;

    private WorkflowOutcome workflowOutcome;

    /**
     * When the application entered this applicationStatus.
     */
    private LocalDateTime statusDateTime;

    /**
     * Who changed the applicationStatus.
     */
    private String changedBy;

    /**
     * Optional remarks.
     */
    private String remarks;
}
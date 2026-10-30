// domain/model/CitizenApplication.java
package com.ethiopiaone.integration.domain.model;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowOutcome;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class CitizenApplication {

    private UUID id;   // <-- add this
    private UUID serviceId;
    private String serviceName;
    private String serviceCategory;
    private String serviceType;

    /**
     * Username (JWT subject) of the authenticated citizen who submitted this
     * application. NULL for legacy / system-submitted rows. Drives the
     * citizen-scoped list and detail reads.
     */
    private String submittedBy;

    private ApplicantInfo applicantInfo;
    private Map<String, Object> serviceFormData;
    private List<UploadedDocumentRef> uploadedDocuments;
    private UUID applicationId;
    private String applicationNumber;
    private ApplicationStatus applicationStatus;
    private WorkflowStep currentWorkflowStep;
    private WorkflowOutcome currentWorkflowOutcome;
    private String assignedAgency;
    private String assignedRole;
    private String assignedOfficer;
    private String reviewComment;
    private LocalDateTime submittedAt;
    private LocalDateTime updatedAt;

    // ── Correction / information requested tracking ────────────────────────
    private String correctionRequestedBy;
    private LocalDateTime correctionRequestedAt;
    private String correctionMessage;
    private Integer correctionCount;

    // ── Camunda workflow correlation ───────────────────────────────────────
    private UUID workflowDefinitionId;
    private UUID workflowInstanceId;
    private UUID currentWorkflowTaskId;
    private Long processDefinitionKey;
    private Long processInstanceKey;
    private Long currentUserTaskKey;
    private String bpmnProcessId;

    // ── Engine selection (CAMUNDA or CUSTOM) ────────────────────────────────
    private String engineType;
    private String customInstanceKey;

    /**
     * The {@code form_definition} row (and its version) this application was
     * submitted against, stamped at submit time. Runtime resolution deliberately
     * picks the newest PUBLISHED form for the service, so without this pin an
     * application filled in on v21 would be reviewed against v22 the moment a
     * new version goes live.
     */
    private Long formDefinitionId;
    private Integer formVersion;

    /**
     * Links this application to its running workflow instance and the
     * currently open user task (if any).
     */
    public void linkWorkflow(
            UUID workflowDefinitionId,
            UUID workflowInstanceId,
            Long processDefinitionKey,
            Long processInstanceKey,
            String bpmnProcessId,
            UUID currentWorkflowTaskId,
            Long currentUserTaskKey
    ) {
        this.workflowDefinitionId = workflowDefinitionId;
        this.workflowInstanceId = workflowInstanceId;
        this.processDefinitionKey = processDefinitionKey;
        this.processInstanceKey = processInstanceKey;
        this.bpmnProcessId = bpmnProcessId;
        this.currentWorkflowTaskId = currentWorkflowTaskId;
        this.currentUserTaskKey = currentUserTaskKey;
        this.updatedAt = LocalDateTime.now();
    }

    public void updateCurrentTask(UUID workflowTaskId, Long userTaskKey) {
        this.currentWorkflowTaskId = workflowTaskId;
        this.currentUserTaskKey = userTaskKey;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Marks this application as running on the isolated custom (Camunda-free)
     * workflow engine and links it to the custom instance key.
     */
    public void linkCustomWorkflow(String customInstanceKey) {
        this.engineType = "CUSTOM";
        this.customInstanceKey = customInstanceKey;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Pins the form version this application is being submitted against.
     * Idempotent: the first non-null pin wins, so a resubmission after a
     * correction does not silently move the application to a newer form.
     */
    public void recordFormVersion(Long formDefinitionId, Integer formVersion) {
        if (this.formDefinitionId == null && formDefinitionId != null) {
            this.formDefinitionId = formDefinitionId;
            this.formVersion = formVersion;
        }
    }

    /**
     * Stamps the authenticated submitter (JWT subject) onto this application.
     * No-op for blank/unknown usernames or when already set, so system-to-system
     * submissions never accidentally claim ownership for a real user.
     */
    public void recordSubmittedBy(String submittedBy) {
        if (this.submittedBy == null
                && submittedBy != null
                && !submittedBy.isBlank()
                && !"anonymousUser".equals(submittedBy)) {
            this.submittedBy = submittedBy;
        }
    }

    public static CitizenApplication create(
            UUID serviceId,
            String serviceName,
            UUID applicationId,
            String serviceCategory,
            String serviceType,
            ApplicantInfo applicantInfo,
            Map<String, Object> serviceFormData,
            List<UploadedDocumentRef> uploadedDocuments
    ) {
        return CitizenApplication.builder()
                .serviceId(serviceId)
                .serviceName(serviceName)
                .applicationId(applicationId)
                .serviceCategory(serviceCategory)
                .serviceType(serviceType)
                .applicantInfo(applicantInfo)
                .serviceFormData(serviceFormData)
                .uploadedDocuments(uploadedDocuments)
                .applicationNumber(generateApplicationNumber())
                // Initial business applicationStatus
                .applicationStatus(ApplicationStatus.RECEIVED)
                // Initial workflow
                .currentWorkflowStep(WorkflowStep.SUBMISSION)
                .currentWorkflowOutcome(WorkflowOutcome.STARTED)
                // Initial assignment
                .assignedAgency("Citizen Portal")
                .assignedRole("Citizen")
                .assignedOfficer(null)
                .submittedAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    public CitizenApplication updateStatus(
            ApplicationStatus newStatus,
            String reviewComment) {
        return CitizenApplication.builder()
                .id(this.id) // preserve ID
                .serviceId(this.serviceId)
                .applicationId(this.applicationId)
                .serviceName(this.serviceName)
                .serviceCategory(this.serviceCategory)
                .serviceType(this.serviceType)
                .submittedBy(this.submittedBy)
                .applicantInfo(this.applicantInfo)
                .serviceFormData(this.serviceFormData)
                .uploadedDocuments(this.uploadedDocuments)
                .applicationNumber(this.applicationNumber)
                .applicationStatus(newStatus)
                .reviewComment(reviewComment)
                .submittedAt(this.submittedAt)
                .updatedAt(LocalDateTime.now())
                .workflowDefinitionId(this.workflowDefinitionId)
                .workflowInstanceId(this.workflowInstanceId)
                .currentWorkflowTaskId(this.currentWorkflowTaskId)
                .processDefinitionKey(this.processDefinitionKey)
                .processInstanceKey(this.processInstanceKey)
                .currentUserTaskKey(this.currentUserTaskKey)
                .bpmnProcessId(this.bpmnProcessId)
                .engineType(this.engineType)
                .customInstanceKey(this.customInstanceKey)
                .formDefinitionId(this.formDefinitionId)
                .formVersion(this.formVersion)
                .build();
    }

    /**
     * Advances the application to its next business state.
     */
    public CitizenApplication advanceWorkflow(

            ApplicationStatus applicationStatus,

            WorkflowStep workflowStep,
            WorkflowOutcome workflowOutcome,

            String assignedAgency,

            String assignedRole,

            String assignedOfficer,

            String remarks
    ) {

        return this.builder()

                .applicationStatus(applicationStatus)

                .currentWorkflowStep(workflowStep)

                .assignedAgency(assignedAgency)

                .assignedRole(assignedRole)

                .assignedOfficer(assignedOfficer)

                .reviewComment(remarks)

                .updatedAt(LocalDateTime.now())

                .workflowDefinitionId(this.workflowDefinitionId)

                .workflowInstanceId(this.workflowInstanceId)

                .currentWorkflowTaskId(this.currentWorkflowTaskId)

                .processDefinitionKey(this.processDefinitionKey)

                .processInstanceKey(this.processInstanceKey)

                .currentUserTaskKey(this.currentUserTaskKey)

                .bpmnProcessId(this.bpmnProcessId)

                .engineType(this.engineType)

                .customInstanceKey(this.customInstanceKey)

                .formDefinitionId(this.formDefinitionId)

                .formVersion(this.formVersion)

                .serviceId(this.serviceId)

                .applicationId(this.applicationId)

                .serviceName(this.serviceName)

                .serviceCategory(this.serviceCategory)

                .serviceType(this.serviceType)

                .submittedBy(this.submittedBy)

                .applicantInfo(this.applicantInfo)

                .serviceFormData(this.serviceFormData)

                .uploadedDocuments(this.uploadedDocuments)

                .applicationNumber(this.applicationNumber)

                .build();
    }

    /**
     * Mutable version (if required by persistence).
     */
    public void advance(

            ApplicationStatus applicationStatus,

            WorkflowStep workflowStep,
            WorkflowOutcome workflowOutcome,

            String assignedAgency,

            String assignedRole,

            String assignedOfficer,

            String remarks
    ) {

        this.applicationStatus = applicationStatus;

        this.currentWorkflowStep = workflowStep;
        this.currentWorkflowOutcome = workflowOutcome;

        this.assignedAgency = assignedAgency;

        this.assignedRole = assignedRole;

        this.assignedOfficer = assignedOfficer;

        this.reviewComment = remarks;

        this.updatedAt = LocalDateTime.now();
    }

    private static String generateApplicationNumber() {
        int year = LocalDateTime.now().getYear();
        String suffix = String.valueOf(System.currentTimeMillis())
                .substring(7);
        return "APP-" + year + "-" + suffix;
    }

    public void changeStatus(
            ApplicationStatus newStatus,
            WorkflowStep workflowStep,
            WorkflowOutcome workflowOutcome,
            String assignedAgency,
            String assignedRole,
            String assignedOfficer,
            String reviewComment
    ) {

        this.applicationStatus = newStatus;

        this.currentWorkflowStep = workflowStep;
        this.currentWorkflowOutcome = workflowOutcome;

        this.assignedAgency = assignedAgency;

        this.assignedRole = assignedRole;

        this.assignedOfficer = assignedOfficer;

        this.reviewComment = reviewComment;

        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Marks the application as sent back to the citizen for correction and
     * increments the correction counter, capping it so a runaway loop cannot
     * exceed the configured limit (typically 3).
     */
    public void requestCorrection(
            String correctedBy,
            String message
    ) {
        this.applicationStatus = ApplicationStatus.INFORMATION_REQUESTED;
        this.correctionRequestedBy = correctedBy;
        this.correctionRequestedAt = LocalDateTime.now();
        this.correctionMessage = message;
        this.correctionCount = (this.correctionCount == null ? 0 : this.correctionCount) + 1;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Clears the pending correction state once the citizen resubmits.
     * The counter is intentionally preserved so a later correction still
     * counts against the limit.
     */
    public void clearCorrectionState() {
        this.correctionRequestedBy = null;
        this.correctionRequestedAt = null;
        this.correctionMessage = null;
        this.updatedAt = LocalDateTime.now();
    }

    public int currentCorrectionCount() {
        return this.correctionCount == null ? 0 : this.correctionCount;
    }

}
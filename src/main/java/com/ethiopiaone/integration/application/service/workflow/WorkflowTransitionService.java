package com.ethiopiaone.integration.application.service.workflow;


import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.enums.WorkflowOutcome;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.AllowedTransition;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowAction;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class WorkflowTransitionService {

    public List<AllowedTransition> getAllowedTransitions(

            ApplicationStatus status,
            WorkflowStep step

    ) {

        return switch (status) {

            case DRAFT -> List.of(

                    transition(

                            WorkflowAction.MARK_RECEIVED,
                            "Submit Application",
                            ApplicationStatus.SUBMITTED,
                            WorkflowStep.SUBMISSION,
                            WorkflowOutcome.COMPLETED,
                            "primary",
                            false,
                            "Submit this application?"

                    )

            );

            case SUBMITTED -> List.of(

                    transition(

                            WorkflowAction.MARK_RECEIVED,
                            "Mark Received",
                            ApplicationStatus.RECEIVED,
                            WorkflowStep.DOCUMENT_VERIFICATION,
                            WorkflowOutcome.STARTED,
                            "primary",
                            false,
                            "Mark application as received?"

                    )

            );

            case RECEIVED -> List.of(

                    transition(

                            WorkflowAction.MARK_RECEIVED,
                            "Mark Received",
                            ApplicationStatus.UNDER_REVIEW,
                            WorkflowStep.DOCUMENT_VERIFICATION,
                            WorkflowOutcome.STARTED,
                            "primary",
                            false,
                            "Mark application as received?"

                    ),

                    transition(

                            WorkflowAction.VERIFY_DOCUMENTS,
                            "Verify Documents",
                            ApplicationStatus.UNDER_REVIEW,
                            WorkflowStep.DOCUMENT_VERIFICATION,
                            WorkflowOutcome.STARTED,
                            "info",
                            false,
                            "Begin document verification?"

                    ),

                    transition(

                            WorkflowAction.RETURN_TO_CITIZEN,
                            "Return to Citizen",
                            ApplicationStatus.SUBMITTED,
                            WorkflowStep.SUBMISSION,
                            WorkflowOutcome.RETURNED,
                            "warning",
                            true,
                            "Return application for correction?"

                    )

            );

            case UNDER_REVIEW -> switch (step) {

                case DOCUMENT_VERIFICATION -> List.of(

                        transition(

                                WorkflowAction.SEND_TO_PAYMENT,
                                "Send To Payment",
                                ApplicationStatus.UNDER_REVIEW,
                                WorkflowStep.PAYMENT,
                                WorkflowOutcome.STARTED,
                                "primary",
                                false,
                                "Documents verified. Continue to payment?"

                        ),

                        transition(

                                WorkflowAction.RETURN_FOR_CORRECTION,
                                "Return for Correction",
                                ApplicationStatus.INFORMATION_REQUESTED,
                                WorkflowStep.DOCUMENT_VERIFICATION,
                                WorkflowOutcome.RETURNED,
                                "warning",
                                true,
                                "Return documents for correction?"

                        ),

                        transition(

                                WorkflowAction.REJECT,
                                "Reject Documents",
                                ApplicationStatus.REJECTED,
                                WorkflowStep.DOCUMENT_VERIFICATION,
                                WorkflowOutcome.REJECTED,
                                "danger",
                                true,
                                "Reject application?"

                        )

                );

                case PAYMENT -> List.of(

                        transition(

                                WorkflowAction.PAYMENT_CONFIRMED,
                                "Payment Confirmed",
                                ApplicationStatus.UNDER_REVIEW,
                                WorkflowStep.SUPERVISOR_REVIEW,
                                WorkflowOutcome.STARTED,
                                "success",
                                false,
                                "Payment confirmed?"

                        ),

                        transition(

                                WorkflowAction.RETURN_FOR_CORRECTION,
                                "Return for Correction",
                                ApplicationStatus.INFORMATION_REQUESTED,
                                WorkflowStep.PAYMENT,
                                WorkflowOutcome.RETURNED,
                                "warning",
                                true,
                                "Return payment for correction?"

                        ),

                        transition(

                                WorkflowAction.PAYMENT_FAILED,
                                "Payment Failed",
                                ApplicationStatus.UNDER_REVIEW,
                                WorkflowStep.PAYMENT,
                                WorkflowOutcome.FAILED,
                                "danger",
                                true,
                                "Payment failed?"

                        )

                );

                case SUPERVISOR_REVIEW -> List.of(

                        transition(

                                WorkflowAction.APPROVE,
                                "Approve",
                                ApplicationStatus.APPROVED,
                                WorkflowStep.ISSUANCE,
                                WorkflowOutcome.APPROVED,
                                "success",
                                false,
                                "Approve application?"

                        ),

                        transition(

                                WorkflowAction.RETURN_FOR_CORRECTION,
                                "Return for Correction",
                                ApplicationStatus.INFORMATION_REQUESTED,
                                WorkflowStep.SUPERVISOR_REVIEW,
                                WorkflowOutcome.RETURNED,
                                "warning",
                                true,
                                "Return application for correction?"

                        ),

                        transition(

                                WorkflowAction.REJECT,
                                "Reject",
                                ApplicationStatus.REJECTED,
                                WorkflowStep.SUPERVISOR_REVIEW,
                                WorkflowOutcome.REJECTED,
                                "danger",
                                true,
                                "Reject application?"

                        ),

                        transition(

                                WorkflowAction.ESCALATE,
                                "Escalate",
                                ApplicationStatus.UNDER_REVIEW,
                                WorkflowStep.SUPERVISOR_REVIEW,
                                WorkflowOutcome.ESCALATED,
                                "warning",
                                true,
                                "Escalate application?"

                        )

                );

                default -> List.of();

            };

            case INFORMATION_REQUESTED -> List.of(

                    transition(

                            WorkflowAction.RESUBMIT,
                            "Resubmit Application",
                            ApplicationStatus.UNDER_REVIEW,
                            WorkflowStep.DOCUMENT_VERIFICATION,
                            WorkflowOutcome.STARTED,
                            "primary",
                            false,
                            "Citizen resubmitted. Re-enter review?"

                    )

            );

            case APPROVED -> List.of(

                    transition(

                            WorkflowAction.ISSUE_DOCUMENT,
                            "Issue Document",
                            ApplicationStatus.COMPLETED,
                            WorkflowStep.ISSUANCE,
                            WorkflowOutcome.COMPLETED,
                            "success",
                            false,
                            "Issue document?"

                    )

            );

            case REJECTED,
                    COMPLETED,
                    CANCELLED -> List.of();

        };

    }

    /**
     * Returns the transition matching the selected action.
     */
    public AllowedTransition getTransition(

            ApplicationStatus status,
            WorkflowStep step,
            WorkflowAction action

    ) {

        return getAllowedTransitions(status, step)

                .stream()

                .filter(t -> t.action() == action)

                .findFirst()

                .orElseThrow(() ->

                        new IllegalArgumentException(

                                "Workflow action "

                                        + action

                                        + " is not allowed while application is "

                                        + status

                                        + " at step "

                                        + step

                        )

                );

    }

    /**
     * Helper method to reduce duplicated constructor code.
     */
    private AllowedTransition transition(

            WorkflowAction action,

            String label,

            ApplicationStatus nextStatus,

            WorkflowStep nextStep,

            WorkflowOutcome outcome,

            String buttonStyle,

            boolean requiresComment,

            String confirmationMessage

    ) {

        return new AllowedTransition(

                action,

                label,

                nextStatus,

                nextStep,

                outcome,

                buttonStyle,

                requiresComment,

                confirmationMessage

        );

    }

}

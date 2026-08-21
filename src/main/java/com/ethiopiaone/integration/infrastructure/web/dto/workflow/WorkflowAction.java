package com.ethiopiaone.integration.infrastructure.web.dto.workflow;

public enum WorkflowAction {

    MARK_RECEIVED,

    VERIFY_DOCUMENTS,

    RETURN_TO_CITIZEN,

    SEND_TO_PAYMENT,

    PAYMENT_CONFIRMED,

    PAYMENT_FAILED,

    APPROVE,

    REJECT,

    ESCALATE,

    ISSUE_DOCUMENT

}
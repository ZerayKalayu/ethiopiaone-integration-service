package com.ethiopiaone.integration.infrastructure.email;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.email")
public class EmailProperties {

    private String from = "noreply@ethiopiaone.gov.et";
    private String applicationReceivedSubject = "Application Received - EthiopiaOne ServiceFlow";
    private String applicationApprovedSubject = "Application Approved - EthiopiaOne ServiceFlow";
    private String applicationDocsRejectedSubject = "Documents Not Accepted - EthiopiaOne ServiceFlow";
    private String applicationPaymentRejectedSubject = "Payment Not Verified - EthiopiaOne ServiceFlow";
    private String applicationFinalRejectedSubject = "Application Rejected - EthiopiaOne ServiceFlow";
    private String taskAssignmentSubject = "New Task Pending - EthiopiaOne ServiceFlow";
    private String correctionRequestedSubject = "Action Required: Correct Your Application - EthiopiaOne ServiceFlow";
}

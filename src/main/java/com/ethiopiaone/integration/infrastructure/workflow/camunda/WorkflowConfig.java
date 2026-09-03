package com.ethiopiaone.integration.infrastructure.workflow.camunda;

import com.ethiopiaone.integration.application.service.workflow.DefinitionSyncProperties;
import com.ethiopiaone.integration.application.service.workflow.WorkflowProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({WorkflowProperties.class, DefinitionSyncProperties.class})
public class WorkflowConfig {
}

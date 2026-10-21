package com.ethiopiaone.integration;

import com.ethiopiaone.integration.application.service.workflow.WorkflowProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableDiscoveryClient
@EnableAsync
@EnableScheduling
@EnableConfigurationProperties(WorkflowProperties.class)
public class EthiopiaoneIntegrationServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(EthiopiaoneIntegrationServiceApplication.class, args);
	}

}

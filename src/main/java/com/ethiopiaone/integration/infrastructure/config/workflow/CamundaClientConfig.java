package com.ethiopiaone.integration.infrastructure.config.workflow;


import io.camunda.zeebe.client.ZeebeClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.URI;
import java.time.Duration;

@Configuration
public class CamundaClientConfig {

    @Bean
    public ZeebeClient zeebeClient(
            @Value("${camunda.client.zeebe.grpc-address}") String grpcAddress,
            @Value("${camunda.client.zeebe.rest-address}") String restAddress,
            @Value("${camunda.client.auth.username}") String username,
            @Value("${camunda.client.auth.password}") String password
    ) {
        return ZeebeClient.newClientBuilder()
                .gatewayAddress(URI.create(grpcAddress).getAuthority())
                .restAddress(URI.create(restAddress))
                .credentialsProvider(new SessionCookieCredentialsProvider(restAddress, username, password))
                .defaultRequestTimeout(Duration.ofSeconds(30))
                .usePlaintext()
                .build();
    }
}

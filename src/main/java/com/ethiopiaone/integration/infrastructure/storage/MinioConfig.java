// infrastructure/storage/MinioConfig.java
package com.ethiopiaone.integration.infrastructure.storage;

import io.minio.MinioClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class MinioConfig {

    private final MinioProperties properties;

    @Bean
    public MinioClient minioClient() {
        log.info("Connecting to MinIO at: {} (region {})", properties.getEndpoint(), properties.getRegion());
        return MinioClient.builder()
                .endpoint(properties.getEndpoint())
                .credentials(properties.getAccessKey(), properties.getSecretKey())
                .region(properties.getRegion())
                .build();
    }

    @Bean
    public MinioClient minioPublicClient() {
        String publicEndpoint = properties.getPublicEndpoint();
        log.info("Connecting to MinIO (public) at: {} (region {})", publicEndpoint, properties.getRegion());
        return MinioClient.builder()
                .endpoint(publicEndpoint)
                .credentials(properties.getAccessKey(), properties.getSecretKey())
                .region(properties.getRegion())
                .build();
    }
}

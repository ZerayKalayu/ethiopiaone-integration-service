// infrastructure/storage/MinioProperties.java
package com.ethiopiaone.integration.infrastructure.storage;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Map;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "minio")
public class MinioProperties {

    private String endpoint;
    private String publicEndpoint;
    private String accessKey;
    private String secretKey;
    private Map<String, String> bucket;

    /**
     * Explicit region for both MinIO clients. Setting it stops the SDK from
     * issuing a {@code GetBucketLocation} request while presigning, which would
     * otherwise fail whenever the configured endpoint is not reachable from the
     * backend (the browser-facing public endpoint is, by definition, a host
     * the container itself cannot resolve).
     */
    private String region = "us-east-1";

    public String getCitizenDocsBucket() {
        return bucket != null
                ? bucket.getOrDefault("citizen-docs", "citizen-docs")
                : "citizen-docs";
    }

    public String getPublicEndpoint() {
        return publicEndpoint != null ? publicEndpoint : endpoint;
    }
}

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
    private String accessKey;
    private String secretKey;
    private Map<String, String> bucket;

    public String getCitizenDocsBucket() {
        return bucket != null
                ? bucket.getOrDefault("citizen-docs", "citizen-docs")
                : "citizen-docs";
    }
}



/*
package com.ethiopiaone.integration.infrastructure.storage;

import lombok.*;
import org.springframework.boot.context.properties.ConfigurationProperties;



@ConfigurationProperties(prefix = "minio")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MinioProperties {

    private String endpoint;
    private String accessKey;
    private String secretKey;
    private String bucketName;
    private boolean secure;

}*/

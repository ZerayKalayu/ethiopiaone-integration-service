// application/service/MultiFileProperties.java
package com.ethiopiaone.integration.application.service;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "app.multi-file")
public class MultiFileProperties {

    /** Maximum files allowed in a single multi-file batch/field. */
    private int maxFiles = 10;

    /** Maximum size for a single file. */
    private DataSize maxFileSize = DataSize.ofMegabytes(10);

    /** Maximum total size for all files in a batch/field. */
    private DataSize maxTotalSize = DataSize.ofMegabytes(20);

    /** Allowed MIME types for uploaded files. */
    private List<String> allowedTypes = List.of(
            "application/pdf",
            "image/png",
            "image/jpeg",
            "image/jpg"
    );
}

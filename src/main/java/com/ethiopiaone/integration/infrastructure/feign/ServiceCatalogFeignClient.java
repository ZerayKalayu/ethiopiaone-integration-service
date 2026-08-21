// infrastructure/feign/ServiceCatalogFeignClient.java
package com.ethiopiaone.integration.infrastructure.feign;

import com.ethiopiaone.integration.infrastructure.feign.dto.ServiceCatalogResponse;
import com.ethiopiaone.integration.infrastructure.feign.dto.ServiceOfficeResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

@FeignClient(
        name = "service-catalog",
        url = "${feign.client.config.service-catalog.url:}",
        fallback = ServiceCatalogFallback.class
)
public interface ServiceCatalogFeignClient {

    @GetMapping("/api/v1/services/{id}")
    ServiceCatalogResponse findServiceById(@PathVariable UUID id);

    @GetMapping("/api/v1/services/{id}/office")
    ServiceOfficeResponse findOfficeByServiceId(@PathVariable UUID id);
}
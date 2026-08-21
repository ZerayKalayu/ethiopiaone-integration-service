// infrastructure/feign/ServiceCatalogFallback.java
package com.ethiopiaone.integration.infrastructure.feign;

import com.ethiopiaone.integration.infrastructure.feign.dto.ServiceCatalogResponse;
import com.ethiopiaone.integration.infrastructure.feign.dto.ServiceOfficeResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
public class ServiceCatalogFallback implements ServiceCatalogFeignClient {

    @Override
    public ServiceCatalogResponse findServiceById(UUID id) {
        log.warn("service-catalog unavailable — fallback triggered for serviceId={}", id);
        // returning null signals the adapter to check Redis cache
        return null;
    }

    @Override
    public ServiceOfficeResponse findOfficeByServiceId(UUID id) {
        log.warn("service-catalog unavailable — fallback triggered for office, serviceId={}", id);
        return null;
    }
}
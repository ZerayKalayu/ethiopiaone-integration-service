// infrastructure/feign/ServiceCatalogClientAdapter.java
package com.ethiopiaone.integration.infrastructure.feign;

import com.ethiopiaone.integration.application.port.out.ServiceCatalogClient;
import com.ethiopiaone.integration.infrastructure.cache.ServiceCatalogCacheAdapter;
import com.ethiopiaone.integration.infrastructure.feign.dto.ServiceCatalogResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class ServiceCatalogClientAdapter implements ServiceCatalogClient {

    private final ServiceCatalogFeignClient feignClient;
    private final ServiceCatalogCacheAdapter cache;

    @Override
    public Optional<ServiceSummary> findServiceById(UUID serviceId) {
        // 1. Try Redis cache first
        Optional<ServiceSummary> cached = cache.findService(serviceId);
        if (cached.isPresent()) {
            log.debug("Cache hit for serviceId={}", serviceId);
            return cached;
        }

        // 2. Call service-catalog via Feign
        ServiceCatalogResponse response = feignClient.findServiceById(serviceId);

        if (response == null) {
            log.warn("Both Feign and cache missed for serviceId={}", serviceId);
            return Optional.empty();
        }

        // 3. Map and cache the result
        ServiceSummary summary = new ServiceSummary(
                response.id(),
                response.name(),
                response.status(),
                response.categoryName(),
                response.officeName(),
                response.processingDays()
        );

        cache.cacheService(serviceId, summary);
        return Optional.of(summary);
    }

    @Override
    public boolean isServiceActive(UUID serviceId) {
        return findServiceById(serviceId)
                .map(s -> "ACTIVE".equalsIgnoreCase(s.status()))
                .orElse(false);
    }
}
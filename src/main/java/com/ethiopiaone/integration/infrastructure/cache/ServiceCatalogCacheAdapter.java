package com.ethiopiaone.integration.infrastructure.cache;

import com.ethiopiaone.integration.application.port.out.ServiceCatalogClient.ServiceSummary;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class ServiceCatalogCacheAdapter {

    private static final String KEY_PREFIX = "eo:service-catalog:service:";
    private static final Duration DEFAULT_TTL = Duration.ofMinutes(5);

    private final RedisTemplate<String, Object> redisTemplate;

    public Optional<ServiceSummary> findService(UUID serviceId) {
        try {
            Object value = redisTemplate.opsForValue().get(key(serviceId));
            if (value == null) return Optional.empty();

            return Optional.of((ServiceSummary) value);

        } catch (Exception ex) {
            log.warn("Redis read failed for serviceId={}: {}", serviceId, ex.getMessage());
            return Optional.empty();
        }
    }

    public void cacheService(UUID serviceId, ServiceSummary summary) {
        try {
            redisTemplate.opsForValue().set(key(serviceId), summary, DEFAULT_TTL);
        } catch (Exception ex) {
            log.warn("Redis write failed for serviceId={}: {}", serviceId, ex.getMessage());
        }
    }

    public void evict(UUID serviceId) {
        try {
            redisTemplate.delete(key(serviceId));
            log.info("Evicted cache for serviceId={}", serviceId);
        } catch (Exception ex) {
            log.warn("Redis eviction failed for serviceId={}: {}", serviceId, ex.getMessage());
        }
    }

    private String key(UUID serviceId) {
        return KEY_PREFIX + serviceId;
    }
}




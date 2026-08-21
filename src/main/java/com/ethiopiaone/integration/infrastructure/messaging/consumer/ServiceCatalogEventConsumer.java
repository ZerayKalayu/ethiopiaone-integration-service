// infrastructure/messaging/consumer/ServiceCatalogEventConsumer.java
package com.ethiopiaone.integration.infrastructure.messaging.consumer;

import com.ethiopiaone.integration.application.port.out.ServiceIntegrationRepository;
import com.ethiopiaone.integration.domain.enums.ConnectionStatus;
import com.ethiopiaone.integration.domain.enums.RequestStatus;
import com.ethiopiaone.integration.application.port.out.ServiceRequestRepository;
import com.ethiopiaone.integration.application.port.out.IntegrationEventPublisher;
import com.ethiopiaone.integration.domain.event.ServiceRequestStatusChangedEvent;
import com.ethiopiaone.integration.domain.model.RequestStatusHistory;
import com.ethiopiaone.integration.application.port.out.RequestStatusHistoryRepository;
import com.ethiopiaone.integration.infrastructure.cache.ServiceCatalogCacheAdapter;
import com.ethiopiaone.integration.infrastructure.messaging.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class ServiceCatalogEventConsumer {

    private final ServiceIntegrationRepository integrationRepository;
    private final ServiceRequestRepository requestRepository;
    private final RequestStatusHistoryRepository historyRepository;
    private final IntegrationEventPublisher eventPublisher;
    private final ServiceCatalogCacheAdapter cache;

    /**
     * Fired by service-catalog when an admin disables a government service.
     * We must: disable the matching integration + fail any pending requests.
     */
    @RabbitListener(queues = RabbitMQConfig.QUEUE_CATALOG_EVENTS,
            messageConverter = "jsonMessageConverter")
    public void handleServiceDisabled(Map<String, Object> payload) {
        String routingKey = resolveRoutingKey(payload);

        if (RabbitMQConfig.RK_SERVICE_DISABLED.equals(routingKey)) {
            onServiceDisabled(payload);
        } else if (RabbitMQConfig.RK_SERVICE_UPDATED.equals(routingKey)) {
            onServiceUpdated(payload);
        } else {
            log.warn("Unhandled catalog event routingKey={}", routingKey);
        }
    }

    // ── Handlers ──────────────────────────────────────────────────────────────

    private void onServiceDisabled(Map<String, Object> payload) {
        UUID integrationId = UUID.fromString(payload.get("serviceId").toString());
        log.info("Handling ServiceDisabled for serviceId={}", integrationId);

        // 1. Disable the integration config
        integrationRepository.findById(integrationId).ifPresent(integration -> {

            var disabled = integration.toggleEnabled();
            var marked = disabled.markTested(ConnectionStatus.UNREACHABLE);

            integrationRepository.save(marked);

            log.info("Disabled integration for serviceId={} integrationId={}",
                    integrationId, integration.getId());
        });

        // 2. Fail all pending requests for this service
        requestRepository.findByStatus(RequestStatus.SUBMITTED).stream()
                .filter(r -> r.getServiceId().equals(integrationId))
                .forEach(request -> {
                    var failed = request.transitionTo(RequestStatus.FAILED);
                    requestRepository.save(failed);

                    historyRepository.save(RequestStatusHistory.record(
                            failed.getId(),
                            RequestStatus.SUBMITTED,
                            RequestStatus.FAILED,
                            "SYSTEM",
                            "Service disabled by administrator"
                    ));

                    eventPublisher.publishStatusChanged(
                            new ServiceRequestStatusChangedEvent(
                                    failed.getId(),
                                    failed.getReferenceNumber(),
                                    RequestStatus.SUBMITTED,
                                    RequestStatus.FAILED,
                                    LocalDateTime.now().toString(),
                                    "Service has been disabled"
                            )
                    );
                });

        // 3. Evict from Redis
        cache.evict(integrationId);
    }

    private void onServiceUpdated(Map<String, Object> payload) {
        UUID serviceId = UUID.fromString(payload.get("serviceId").toString());
        log.info("Handling ServiceUpdated — evicting cache for serviceId={}", serviceId);
        cache.evict(serviceId);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private String resolveRoutingKey(Map<String, Object> payload) {
        Object key = payload.get("routingKey");
        return key != null ? key.toString() : "";
    }
}
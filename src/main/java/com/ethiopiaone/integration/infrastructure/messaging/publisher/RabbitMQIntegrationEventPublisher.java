// infrastructure/messaging/publisher/RabbitMQIntegrationEventPublisher.java
package com.ethiopiaone.integration.infrastructure.messaging.publisher;

import com.ethiopiaone.integration.application.port.out.IntegrationEventPublisher;
import com.ethiopiaone.integration.domain.event.ServiceRequestStatusChangedEvent;
import com.ethiopiaone.integration.domain.event.ServiceRequestSubmittedEvent;
import com.ethiopiaone.integration.infrastructure.messaging.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RabbitMQIntegrationEventPublisher implements IntegrationEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @Override
    public void publishRequestSubmitted(ServiceRequestSubmittedEvent event) {
        log.info("Publishing ServiceRequestSubmitted: ref={} requestId={}",
                event.referenceNumber(), event.requestId());
        try {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.RK_REQUEST_SUBMITTED,
                    event
            );
        } catch (Exception ex) {
            log.error("Failed to publish ServiceRequestSubmitted event " +
                    "for requestId={}: {}", event.requestId(), ex.getMessage());
        }
    }

    @Override
    public void publishStatusChanged(ServiceRequestStatusChangedEvent event) {
        log.info("Publishing ServiceRequestStatusChanged: ref={} {}→{}",
                event.referenceNumber(), event.fromStatus(), event.toStatus());
        try {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.RK_REQUEST_STATUS_CHANGED,
                    event
            );
        } catch (Exception ex) {
            log.error("Failed to publish ServiceRequestStatusChanged event " +
                    "for requestId={}: {}", event.requestId(), ex.getMessage());
        }
    }
}
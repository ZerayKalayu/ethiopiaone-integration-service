// infrastructure/messaging/config/RabbitMQConfig.java
package com.ethiopiaone.integration.infrastructure.messaging.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // ── Exchange ──────────────────────────────────────────────────────────────
    public static final String EXCHANGE = "ethiopia-one.exchange";

    // ── Routing Keys (Published) ──────────────────────────────────────────────
    public static final String RK_REQUEST_SUBMITTED      = "integration.request.submitted";
    public static final String RK_REQUEST_STATUS_CHANGED = "integration.request.applicationStatus.changed";

    // ── Routing Keys (Consumed from service-catalog) ──────────────────────────
    public static final String RK_SERVICE_DISABLED = "catalog.service.disabled";
    public static final String RK_SERVICE_UPDATED  = "catalog.service.updated";

    // ── Queues ────────────────────────────────────────────────────────────────
    public static final String QUEUE_REQUEST_EVENTS  = "eo-integration.service-request.events";
    public static final String QUEUE_CATALOG_EVENTS  = "eo-integration.catalog-events";

    // ── Dead Letter ───────────────────────────────────────────────────────────
    public static final String EXCHANGE_DLQ          = "ethiopia-one.dlq.exchange";
    public static final String QUEUE_DLQ             = "eo-integration.dlq";

    // ── Exchange Beans ────────────────────────────────────────────────────────

    @Bean
    public TopicExchange ethiopiaOneExchange() {
        return ExchangeBuilder
                .topicExchange(EXCHANGE)
                .durable(true)
                .build();
    }

    @Bean
    public TopicExchange deadLetterExchange() {
        return ExchangeBuilder
                .topicExchange(EXCHANGE_DLQ)
                .durable(true)
                .build();
    }

    // ── Queue Beans ───────────────────────────────────────────────────────────

    @Bean
    public Queue serviceRequestEventsQueue() {
        return QueueBuilder
                .durable(QUEUE_REQUEST_EVENTS)
                .withArgument("x-dead-letter-exchange", EXCHANGE_DLQ)
                .withArgument("x-dead-letter-routing-key", "dlq.integration.request")
                .build();
    }

    @Bean
    public Queue catalogEventsQueue() {
        return QueueBuilder
                .durable(QUEUE_CATALOG_EVENTS)
                .withArgument("x-dead-letter-exchange", EXCHANGE_DLQ)
                .withArgument("x-dead-letter-routing-key", "dlq.integration.catalog")
                .build();
    }

    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable(QUEUE_DLQ).build();
    }

    // ── Bindings ──────────────────────────────────────────────────────────────

    @Bean
    public Binding bindRequestSubmitted() {
        return BindingBuilder
                .bind(serviceRequestEventsQueue())
                .to(ethiopiaOneExchange())
                .with(RK_REQUEST_SUBMITTED);
    }

    @Bean
    public Binding bindRequestStatusChanged() {
        return BindingBuilder
                .bind(serviceRequestEventsQueue())
                .to(ethiopiaOneExchange())
                .with(RK_REQUEST_STATUS_CHANGED);
    }

    @Bean
    public Binding bindServiceDisabled() {
        return BindingBuilder
                .bind(catalogEventsQueue())
                .to(ethiopiaOneExchange())
                .with(RK_SERVICE_DISABLED);
    }

    @Bean
    public Binding bindServiceUpdated() {
        return BindingBuilder
                .bind(catalogEventsQueue())
                .to(ethiopiaOneExchange())
                .with(RK_SERVICE_UPDATED);
    }

    @Bean
    public Binding bindDeadLetter() {
        return BindingBuilder
                .bind(deadLetterQueue())
                .to(deadLetterExchange())
                .with("#");
    }

    // ── Converter + Template ──────────────────────────────────────────────────

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter());
        return template;
    }
}
package com.autoservice.notification.messaging;

import com.autoservice.common.event.DomainEvent;
import com.autoservice.common.messaging.KafkaTopics;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.notification.service.NotificationService;
import com.autoservice.notification.service.StaffNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventsListener {

    private final IdempotentEventProcessor processor;
    private final NotificationService notificationService;
    private final StaffNotificationService staffNotificationService;

    @KafkaListener(topics = {KafkaTopics.CAR_EVENTS, KafkaTopics.REPAIR_EVENTS, KafkaTopics.PARTS_EVENTS,
            KafkaTopics.BILLING_EVENTS})
    public void onEvent(ConsumerRecord<String, DomainEvent> record) {
        DomainEvent event = record.value();
        MDC.put(MessageHeaders.MDC_CORRELATION_ID, correlationId(record, event));
        try {
            log.debug("Received {} for visit {} from {}-{} offset {}", event.getClass().getSimpleName(),
                    event.visitId(), record.topic(), record.partition(), record.offset());
            processor.process(event, record.topic(), () -> {
                notificationService.onEvent(event);
                staffNotificationService.onEvent(event);
            });
        } finally {
            MDC.remove(MessageHeaders.MDC_CORRELATION_ID);
        }
    }

    private String correlationId(ConsumerRecord<String, DomainEvent> record, DomainEvent event) {
        Header header = record.headers().lastHeader(MessageHeaders.CORRELATION_ID);
        if (header != null) {
            return new String(header.value(), StandardCharsets.UTF_8);
        }
        return event.correlationId() != null ? event.correlationId() : "kafka-" + event.eventId();
    }
}

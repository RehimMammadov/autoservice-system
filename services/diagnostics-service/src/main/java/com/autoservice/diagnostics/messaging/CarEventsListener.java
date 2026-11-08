package com.autoservice.diagnostics.messaging;

import com.autoservice.common.event.DomainEvent;
import com.autoservice.common.event.car.CarArrivedEvent;
import com.autoservice.common.event.car.CarAssignedToBayEvent;
import com.autoservice.common.event.car.CarReleasedEvent;
import com.autoservice.common.event.car.VisitCancelledEvent;
import com.autoservice.common.messaging.KafkaTopics;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.diagnostics.service.CarEventHandler;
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
public class CarEventsListener {

    private final IdempotentEventProcessor processor;
    private final CarEventHandler handler;

    @KafkaListener(topics = KafkaTopics.CAR_EVENTS)
    public void onCarEvent(ConsumerRecord<String, DomainEvent> record) {
        DomainEvent event = record.value();
        MDC.put(MessageHeaders.MDC_CORRELATION_ID, correlationId(record, event));
        try {
            log.info("Received {} for visit {} from {}-{} offset {}", event.getClass().getSimpleName(),
                    event.visitId(), record.topic(), record.partition(), record.offset());
            switch (event) {
                case CarArrivedEvent arrived -> processor.process(arrived, record.topic(), () -> handler.onArrived(arrived));
                case CarAssignedToBayEvent assigned -> processor.process(assigned, record.topic(), () -> handler.onAssignedToBay(assigned));
                case VisitCancelledEvent cancelled -> processor.process(cancelled, record.topic(), () -> handler.onCancelled(cancelled));
                case CarReleasedEvent released -> processor.process(released, record.topic(), () -> handler.onReleased(released));
                default -> log.debug("Ignoring {}", event.getClass().getSimpleName());
            }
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

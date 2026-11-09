package com.autoservice.diagnostics.messaging;

import com.autoservice.common.event.DomainEvent;
import com.autoservice.common.event.parts.PartsArrivedEvent;
import com.autoservice.common.event.parts.PartsConsumedEvent;
import com.autoservice.common.event.parts.PartsReleasedEvent;
import com.autoservice.common.event.parts.PartsReservedEvent;
import com.autoservice.common.event.parts.PartsUnavailableEvent;
import com.autoservice.common.messaging.KafkaTopics;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.diagnostics.service.PartsEventHandler;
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
public class PartsEventsListener {

    private final IdempotentEventProcessor processor;
    private final PartsEventHandler handler;

    @KafkaListener(topics = KafkaTopics.PARTS_EVENTS)
    public void onPartsEvent(ConsumerRecord<String, DomainEvent> record) {
        DomainEvent event = record.value();
        MDC.put(MessageHeaders.MDC_CORRELATION_ID, correlationId(record, event));
        try {
            log.info("Received {} for visit {} from {}-{} offset {}", event.getClass().getSimpleName(),
                    event.visitId(), record.topic(), record.partition(), record.offset());
            switch (event) {
                case PartsReservedEvent reserved -> processor.process(reserved, record.topic(),
                        () -> handler.onReserved(reserved));
                case PartsUnavailableEvent unavailable -> processor.process(unavailable, record.topic(),
                        () -> handler.onUnavailable(unavailable));
                case PartsArrivedEvent arrived -> processor.process(arrived, record.topic(),
                        () -> handler.onArrived(arrived));
                case PartsReleasedEvent released -> processor.process(released, record.topic(),
                        () -> handler.onReleased(released));
                case PartsConsumedEvent consumed -> processor.process(consumed, record.topic(),
                        () -> handler.onConsumed(consumed));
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

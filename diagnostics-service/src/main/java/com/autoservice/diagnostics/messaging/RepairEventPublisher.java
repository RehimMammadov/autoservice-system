package com.autoservice.diagnostics.messaging;

import com.autoservice.common.event.DomainEvent;
import com.autoservice.common.messaging.KafkaTopics;
import com.autoservice.common.messaging.MessageHeaders;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.nio.charset.StandardCharsets;

@Slf4j
@Component
@RequiredArgsConstructor
public class RepairEventPublisher {

    private final KafkaTemplate<String, DomainEvent> kafkaTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(DomainEvent event) {
        String eventType = event.getClass().getSimpleName();
        ProducerRecord<String, DomainEvent> record =
                new ProducerRecord<>(KafkaTopics.REPAIR_EVENTS, String.valueOf(event.visitId()), event);
        addHeader(record, MessageHeaders.CORRELATION_ID, event.correlationId());
        addHeader(record, MessageHeaders.EVENT_ID, event.eventId().toString());
        addHeader(record, MessageHeaders.EVENT_TYPE, eventType);

        kafkaTemplate.send(record).whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish {} for visit {} [correlationId={}]",
                        eventType, event.visitId(), event.correlationId(), ex);
                return;
            }
            log.info("Published {} for visit {} to {}-{} offset {} [correlationId={}]",
                    eventType, event.visitId(),
                    result.getRecordMetadata().topic(),
                    result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset(),
                    event.correlationId());
        });
    }

    private void addHeader(ProducerRecord<String, DomainEvent> record, String name, String value) {
        if (value != null) {
            record.headers().add(name, value.getBytes(StandardCharsets.UTF_8));
        }
    }
}

package com.autoservice.reception.messaging;

import com.autoservice.common.event.DomainEvent;
import com.autoservice.common.event.repair.DiagnosisCompletedEvent;
import com.autoservice.common.event.repair.EstimateApprovedEvent;
import com.autoservice.common.event.repair.EstimateSentEvent;
import com.autoservice.common.event.repair.RepairCompletedEvent;
import com.autoservice.common.event.repair.RepairStartedEvent;
import com.autoservice.common.messaging.KafkaTopics;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.reception.service.VisitService;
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
public class RepairEventsListener {

    private final IdempotentEventProcessor processor;
    private final VisitService visitService;

    @KafkaListener(topics = KafkaTopics.REPAIR_EVENTS)
    public void onRepairEvent(ConsumerRecord<String, DomainEvent> record) {
        DomainEvent event = record.value();
        MDC.put(MessageHeaders.MDC_CORRELATION_ID, correlationId(record, event));
        try {
            log.info("Received {} for visit {} from {}-{} offset {}", event.getClass().getSimpleName(),
                    event.visitId(), record.topic(), record.partition(), record.offset());
            switch (event) {
                case DiagnosisCompletedEvent completed -> processor.process(completed, record.topic(),
                        () -> visitService.onDiagnosisCompleted(completed.visitId(), completed.faultCount()));
                case EstimateSentEvent sent -> processor.process(sent, record.topic(),
                        () -> visitService.onEstimateSent(sent.visitId()));
                case EstimateApprovedEvent decided -> processor.process(decided, record.topic(),
                        () -> visitService.onEstimateDecided(decided.visitId(), decided.rejectedByClient(),
                                decided.estimatedCompletion()));
                case RepairStartedEvent started -> processor.process(started, record.topic(),
                        () -> visitService.onRepairStarted(started.visitId(), started.estimatedCompletion()));
                case RepairCompletedEvent repaired -> processor.process(repaired, record.topic(),
                        () -> visitService.onRepairCompleted(repaired.visitId()));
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

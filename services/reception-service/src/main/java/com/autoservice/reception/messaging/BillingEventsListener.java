package com.autoservice.reception.messaging;

import com.autoservice.common.event.DomainEvent;
import com.autoservice.common.event.billing.InvoiceStatusChangedEvent;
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
public class BillingEventsListener {

    private final IdempotentEventProcessor processor;
    private final VisitService visitService;

    @KafkaListener(topics = KafkaTopics.BILLING_EVENTS)
    public void onBillingEvent(ConsumerRecord<String, DomainEvent> record) {
        DomainEvent event = record.value();
        MDC.put(MessageHeaders.MDC_CORRELATION_ID, correlationId(record, event));
        try {
            log.info("Received {} for visit {} from {}-{} offset {}", event.getClass().getSimpleName(),
                    event.visitId(), record.topic(), record.partition(), record.offset());
            if (event instanceof InvoiceStatusChangedEvent invoice) {
                processor.process(invoice, record.topic(), () -> visitService.onInvoiceStatusChanged(
                        invoice.visitId(), invoice.invoiceNumber(), invoice.status(), invoice.amountDue()));
            } else {
                log.debug("Ignoring {}", event.getClass().getSimpleName());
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

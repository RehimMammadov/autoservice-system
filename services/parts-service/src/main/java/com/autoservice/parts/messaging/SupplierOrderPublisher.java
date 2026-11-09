package com.autoservice.parts.messaging;

import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.common.messaging.RabbitQueues;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class SupplierOrderPublisher {

    private final RabbitTemplate rabbitTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void publish(SupplierOrderRequest request) {
        try {
            rabbitTemplate.convertAndSend(RabbitQueues.EXCHANGE, RabbitQueues.SUPPLIER_ORDER, request, message -> {
                message.getMessageProperties().setMessageId(request.requestId().toString());
                if (request.correlationId() != null) {
                    message.getMessageProperties().setHeader(MessageHeaders.CORRELATION_ID, request.correlationId());
                }
                return message;
            });
            log.info("Supplier order request {} for {} sent to {} ({}, shortage {})", request.requestId(),
                    request.partNumber(), RabbitQueues.SUPPLIER_ORDER, request.reason(), request.shortage());
        } catch (AmqpException ex) {
            log.error("Failed to send supplier order request for {}", request.partNumber(), ex);
        }
    }
}

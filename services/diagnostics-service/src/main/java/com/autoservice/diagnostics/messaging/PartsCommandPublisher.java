package com.autoservice.diagnostics.messaging;

import com.autoservice.common.command.ReservePartsCommand;
import com.autoservice.common.event.parts.PartLine;
import com.autoservice.common.event.repair.EstimateApprovedEvent;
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
public class PartsCommandPublisher {

    private final RabbitTemplate rabbitTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEstimateApproved(EstimateApprovedEvent event) {
        if (event.approvedParts().isEmpty()) {
            return;
        }
        ReservePartsCommand command = ReservePartsCommand.of(event.correlationId(), event.visitId(),
                event.inspectionId(), event.approvedParts());
        try {
            rabbitTemplate.convertAndSend(RabbitQueues.EXCHANGE, RabbitQueues.PARTS_RESERVE, command, message -> {
                message.getMessageProperties().setMessageId(command.commandId().toString());
                if (command.correlationId() != null) {
                    message.getMessageProperties().setHeader(MessageHeaders.CORRELATION_ID, command.correlationId());
                }
                return message;
            });
            log.info("Sent reserve command {} for visit {} to {}: {}", command.commandId(), command.visitId(),
                    RabbitQueues.PARTS_RESERVE, command.parts().stream().map(PartLine::partNumber).toList());
        } catch (AmqpException ex) {
            log.error("Failed to send reserve command for visit {} [correlationId={}]", event.visitId(),
                    event.correlationId(), ex);
        }
    }
}

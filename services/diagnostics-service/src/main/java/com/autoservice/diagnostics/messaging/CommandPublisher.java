package com.autoservice.diagnostics.messaging;

import com.autoservice.common.command.BillingDocumentCommand;
import com.autoservice.common.command.ClosePartRequestsCommand;
import com.autoservice.common.command.ConsumePartsCommand;
import com.autoservice.common.command.ReleasePartsCommand;
import com.autoservice.common.command.ReservePartsCommand;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.common.messaging.RabbitQueues;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class CommandPublisher {

    private final RabbitTemplate rabbitTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReserve(ReservePartsCommand command) {
        send(RabbitQueues.PARTS_RESERVE, command, command.commandId(), command.correlationId(), command.visitId(),
                command.parts().size() + " line(s)");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRelease(ReleasePartsCommand command) {
        send(RabbitQueues.PARTS_RELEASE, command, command.commandId(), command.correlationId(), command.visitId(),
                command.reason() + ", " + (command.releaseAll() ? "all parts" : command.parts().size() + " line(s)"));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onConsume(ConsumePartsCommand command) {
        send(RabbitQueues.PARTS_CONSUME, command, command.commandId(), command.correlationId(), command.visitId(),
                "write-off after repair");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCloseRequests(ClosePartRequestsCommand command) {
        send(RabbitQueues.PARTS_REQUESTS_CLOSE, command, command.commandId(), command.correlationId(),
                command.visitId(), "close part requests not added to faults, " + command.faultPartNumbers().size()
                        + " part number(s) in faults");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBilling(BillingDispatch dispatch) {
        BillingDocumentCommand command = dispatch.command();
        send(dispatch.queue(), command, command.commandId(), command.correlationId(), command.visitId(),
                command.works().size() + " work(s), " + command.parts().size() + " part line(s)");
    }

    private void send(String queue, Object command, UUID commandId, String correlationId, Long visitId,
                      String details) {
        try {
            rabbitTemplate.convertAndSend(RabbitQueues.EXCHANGE, queue, command, message -> {
                message.getMessageProperties().setMessageId(commandId.toString());
                if (correlationId != null) {
                    message.getMessageProperties().setHeader(MessageHeaders.CORRELATION_ID, correlationId);
                }
                return message;
            });
            log.info("Sent {} {} for visit {} to {}: {}", command.getClass().getSimpleName(), commandId, visitId,
                    queue, details);
        } catch (AmqpException ex) {
            log.error("Failed to send {} for visit {} to {} [correlationId={}]", command.getClass().getSimpleName(),
                    visitId, queue, correlationId, ex);
        }
    }
}

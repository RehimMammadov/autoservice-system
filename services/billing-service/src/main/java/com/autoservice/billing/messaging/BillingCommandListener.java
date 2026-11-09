package com.autoservice.billing.messaging;

import com.autoservice.billing.model.DocumentKind;
import com.autoservice.billing.service.BillingService;
import com.autoservice.common.command.BillingDocumentCommand;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.common.messaging.RabbitQueues;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class BillingCommandListener {

    private final BillingService billingService;

    @RabbitListener(queues = RabbitQueues.BILLING_ESTIMATE)
    public void onEstimate(@Payload BillingDocumentCommand command,
                           @Header(name = MessageHeaders.CORRELATION_ID, required = false) String correlationId) {
        handle(DocumentKind.ESTIMATE, command, correlationId);
    }

    @RabbitListener(queues = RabbitQueues.BILLING_INVOICE)
    public void onInvoice(@Payload BillingDocumentCommand command,
                          @Header(name = MessageHeaders.CORRELATION_ID, required = false) String correlationId) {
        handle(DocumentKind.INVOICE, command, correlationId);
    }

    private void handle(DocumentKind kind, BillingDocumentCommand command, String correlationId) {
        MDC.put(MessageHeaders.MDC_CORRELATION_ID, correlationId != null ? correlationId : command.correlationId());
        try {
            log.info("Received {} command {} for visit {}: {} work(s), {} part line(s)", kind, command.commandId(),
                    command.visitId(), command.works().size(), command.parts().size());
            billingService.issue(kind, command);
        } finally {
            MDC.remove(MessageHeaders.MDC_CORRELATION_ID);
        }
    }
}

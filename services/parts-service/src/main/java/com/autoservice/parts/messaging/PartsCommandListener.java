package com.autoservice.parts.messaging;

import com.autoservice.common.command.ClosePartRequestsCommand;
import com.autoservice.common.command.ConsumePartsCommand;
import com.autoservice.common.command.ReleasePartsCommand;
import com.autoservice.common.command.ReservePartsCommand;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.common.messaging.RabbitQueues;
import com.autoservice.parts.service.PartRequestService;
import com.autoservice.parts.service.ReservationService;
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
public class PartsCommandListener {

    private final ReservationService reservationService;
    private final PartRequestService partRequestService;

    @RabbitListener(queues = RabbitQueues.PARTS_RESERVE)
    public void onReserve(@Payload ReservePartsCommand command,
                          @Header(name = MessageHeaders.CORRELATION_ID, required = false) String correlationId) {
        withCorrelation(correlationId, command.correlationId(), () -> {
            log.info("Received reserve command {} for visit {}: {} line(s)", command.commandId(),
                    command.visitId(), command.parts().size());
            reservationService.reserve(command);
        });
    }

    @RabbitListener(queues = RabbitQueues.PARTS_RELEASE)
    public void onRelease(@Payload ReleasePartsCommand command,
                          @Header(name = MessageHeaders.CORRELATION_ID, required = false) String correlationId) {
        withCorrelation(correlationId, command.correlationId(), () -> {
            log.info("Received release command {} for visit {} ({}): {}", command.commandId(), command.visitId(),
                    command.reason(), command.releaseAll() ? "all parts" : command.parts().size() + " line(s)");
            reservationService.release(command);
        });
    }

    @RabbitListener(queues = RabbitQueues.PARTS_CONSUME)
    public void onConsume(@Payload ConsumePartsCommand command,
                          @Header(name = MessageHeaders.CORRELATION_ID, required = false) String correlationId) {
        withCorrelation(correlationId, command.correlationId(), () -> {
            log.info("Received consume command {} for visit {}", command.commandId(), command.visitId());
            reservationService.consume(command);
        });
    }

    @RabbitListener(queues = RabbitQueues.PARTS_REQUESTS_CLOSE)
    public void onCloseRequests(@Payload ClosePartRequestsCommand command,
                                @Header(name = MessageHeaders.CORRELATION_ID, required = false) String correlationId) {
        withCorrelation(correlationId, command.correlationId(), () -> {
            int closed = partRequestService.closeNotInFaults(command);
            log.info("Received close requests command {} for visit {}: {} open request(s) closed",
                    command.commandId(), command.visitId(), closed);
        });
    }

    private void withCorrelation(String header, String fallback, Runnable action) {
        MDC.put(MessageHeaders.MDC_CORRELATION_ID, header != null ? header : fallback);
        try {
            action.run();
        } finally {
            MDC.remove(MessageHeaders.MDC_CORRELATION_ID);
        }
    }
}

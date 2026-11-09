package com.autoservice.parts.messaging;

import com.autoservice.common.command.ReservePartsCommand;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.common.messaging.RabbitQueues;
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
public class ReservePartsListener {

    private final ReservationService reservationService;

    @RabbitListener(queues = RabbitQueues.PARTS_RESERVE)
    public void onReserve(@Payload ReservePartsCommand command,
                          @Header(name = MessageHeaders.CORRELATION_ID, required = false) String correlationId) {
        MDC.put(MessageHeaders.MDC_CORRELATION_ID, correlationId != null ? correlationId : command.correlationId());
        try {
            log.info("Received reserve command {} for visit {}: {} line(s)", command.commandId(),
                    command.visitId(), command.parts().size());
            reservationService.reserve(command);
        } finally {
            MDC.remove(MessageHeaders.MDC_CORRELATION_ID);
        }
    }
}

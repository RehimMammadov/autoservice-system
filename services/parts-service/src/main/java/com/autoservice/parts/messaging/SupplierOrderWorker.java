package com.autoservice.parts.messaging;

import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.common.messaging.RabbitQueues;
import com.autoservice.parts.service.SupplierOrderService;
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
public class SupplierOrderWorker {

    private final SupplierOrderService supplierOrderService;

    @RabbitListener(queues = RabbitQueues.SUPPLIER_ORDER)
    public void onSupplierOrderRequest(@Payload SupplierOrderRequest request,
                                       @Header(name = MessageHeaders.CORRELATION_ID, required = false) String correlationId) {
        MDC.put(MessageHeaders.MDC_CORRELATION_ID, correlationId != null ? correlationId : request.correlationId());
        try {
            log.info("Received supplier order request {} for {} ({})", request.requestId(), request.partNumber(),
                    request.reason());
            supplierOrderService.placeAutomatic(request);
        } finally {
            MDC.remove(MessageHeaders.MDC_CORRELATION_ID);
        }
    }
}

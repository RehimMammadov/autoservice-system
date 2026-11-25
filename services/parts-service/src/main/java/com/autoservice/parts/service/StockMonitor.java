package com.autoservice.parts.service;

import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.parts.entity.SparePart;
import com.autoservice.parts.messaging.SupplierOrderRequest;
import com.autoservice.parts.model.OrderReason;
import com.autoservice.parts.model.SupplierOrderStatus;
import com.autoservice.parts.repository.ReservationRepository;
import com.autoservice.parts.repository.SupplierOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.Collection;

@Slf4j
@Component
@RequiredArgsConstructor
public class StockMonitor {

    private final SupplierOrderRepository supplierOrderRepository;
    private final ReservationRepository reservationRepository;
    private final ApplicationEventPublisher eventPublisher;

    public void check(Collection<SparePart> parts) {
        parts.forEach(this::check);
    }

    public void check(SparePart part) {
        long waiting = reservationRepository.countMissingQuantity(part.getPartNumber());
        boolean low = part.isLowStock();
        if (!low && waiting == 0) {
            return;
        }
        if (supplierOrderRepository.existsByPartIdAndStatus(part.getId(), SupplierOrderStatus.ORDERED)) {
            log.debug("Part {} is low but a supplier order is already open", part.getPartNumber());
            return;
        }
        int shortage = (int) Math.max(0, part.getMinStockLevel() - part.getAvailableQuantity() + waiting);
        OrderReason reason = waiting > 0 ? OrderReason.CUSTOMER_WAITING : OrderReason.LOW_STOCK;
        log.info("Part {} needs restocking: available {}, min {}, waiting repairs need {} -> {}", part.getPartNumber(),
                part.getAvailableQuantity(), part.getMinStockLevel(), waiting, reason);
        eventPublisher.publishEvent(SupplierOrderRequest.of(MDC.get(MessageHeaders.MDC_CORRELATION_ID),
                part.getPartNumber(), shortage, reason));
    }
}

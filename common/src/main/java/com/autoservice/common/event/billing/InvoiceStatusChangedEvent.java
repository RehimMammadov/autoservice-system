package com.autoservice.common.event.billing;

import com.autoservice.common.event.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record InvoiceStatusChangedEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        String invoiceNumber,
        String status,
        BigDecimal total,
        BigDecimal amountDue,
        String currency,
        Integer bonusEarned,
        Integer bonusBalance,
        boolean discountChanged
) implements DomainEvent {

    public static InvoiceStatusChangedEvent of(String correlationId, Long visitId, String invoiceNumber, String status,
                                               BigDecimal total, BigDecimal amountDue, String currency,
                                               Integer bonusEarned, Integer bonusBalance,
                                               boolean discountChanged) {
        return new InvoiceStatusChangedEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId, invoiceNumber,
                status, total, amountDue, currency, bonusEarned, bonusBalance, discountChanged);
    }
}

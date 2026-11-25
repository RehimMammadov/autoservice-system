package com.autoservice.common.command;

import java.time.Instant;
import java.util.UUID;

public record ConsumePartsCommand(
        UUID commandId,
        String correlationId,
        Instant issuedAt,
        Long visitId
) {

    public static ConsumePartsCommand of(String correlationId, Long visitId) {
        return new ConsumePartsCommand(UUID.randomUUID(), correlationId, Instant.now(), visitId);
    }
}

package com.autoservice.common.command;

import com.autoservice.common.event.parts.PartLine;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReservePartsCommand(
        UUID commandId,
        String correlationId,
        Instant issuedAt,
        Long visitId,
        Long inspectionId,
        List<PartLine> parts
) {

    public static ReservePartsCommand of(String correlationId, Long visitId, Long inspectionId, List<PartLine> parts) {
        return new ReservePartsCommand(UUID.randomUUID(), correlationId, Instant.now(), visitId, inspectionId,
                List.copyOf(parts));
    }
}

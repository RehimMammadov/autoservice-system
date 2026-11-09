package com.autoservice.common.command;

import com.autoservice.common.event.parts.PartLine;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReleasePartsCommand(
        UUID commandId,
        String correlationId,
        Instant issuedAt,
        Long visitId,
        List<PartLine> parts,
        ReleaseReason reason
) {

    public static ReleasePartsCommand of(String correlationId, Long visitId, List<PartLine> parts,
                                         ReleaseReason reason) {
        return new ReleasePartsCommand(UUID.randomUUID(), correlationId, Instant.now(), visitId,
                List.copyOf(parts), reason);
    }

    public static ReleasePartsCommand all(String correlationId, Long visitId, ReleaseReason reason) {
        return of(correlationId, visitId, List.of(), reason);
    }

    public boolean releaseAll() {
        return parts.isEmpty();
    }
}

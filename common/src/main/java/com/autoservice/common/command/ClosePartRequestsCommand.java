package com.autoservice.common.command;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ClosePartRequestsCommand(
        UUID commandId,
        String correlationId,
        Instant issuedAt,
        Long visitId,
        Long inspectionId,
        List<String> faultPartNumbers
) {

    public static ClosePartRequestsCommand of(String correlationId, Long visitId, Long inspectionId,
                                              List<String> faultPartNumbers) {
        return new ClosePartRequestsCommand(UUID.randomUUID(), correlationId, Instant.now(), visitId, inspectionId,
                List.copyOf(faultPartNumbers));
    }
}

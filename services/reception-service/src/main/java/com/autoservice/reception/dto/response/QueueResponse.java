package com.autoservice.reception.dto.response;

import java.util.List;

public record QueueResponse(
        int size,
        long freeBays,
        List<QueueEntryResponse> entries
) {
}

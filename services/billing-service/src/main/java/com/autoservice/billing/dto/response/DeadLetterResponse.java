package com.autoservice.billing.dto.response;

import java.util.List;

public record DeadLetterResponse(
        String queue,
        String deadLetterQueue,
        long messages,
        List<Failure> replayed
) {

    public record Failure(String messageId, String exceptionType, String exceptionMessage, String failedAt) {
    }
}

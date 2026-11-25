package com.autoservice.reception.dto.response;

import java.time.Instant;

public record ClientResponse(
        Long id,
        String fullName,
        String phone,
        String email,
        Instant createdAt
) {
}

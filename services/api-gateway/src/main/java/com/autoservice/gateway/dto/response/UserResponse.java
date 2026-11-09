package com.autoservice.gateway.dto.response;

import java.time.Instant;
import java.util.List;

public record UserResponse(
        String username,
        String fullName,
        List<String> roles,
        Instant tokenExpiresAt
) {
}

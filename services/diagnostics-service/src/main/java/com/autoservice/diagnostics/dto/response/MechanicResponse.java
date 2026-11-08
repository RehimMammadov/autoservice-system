package com.autoservice.diagnostics.dto.response;

import com.autoservice.common.model.Specialization;

public record MechanicResponse(
        Long id,
        String fullName,
        Specialization specialization,
        boolean active,
        long workload
) {
}

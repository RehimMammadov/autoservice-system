package com.autoservice.reception.dto.response;

import java.util.List;

public record CarsInServiceResponse(
        int count,
        List<VisitResponse> visits
) {
}

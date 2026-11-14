package com.autoservice.reception.dto.response;

import java.util.List;

public record ClientHistoryResponse(
        ClientResponse client,
        List<CarResponse> cars,
        long totalVisits,
        List<VisitResponse> visits
) {
}

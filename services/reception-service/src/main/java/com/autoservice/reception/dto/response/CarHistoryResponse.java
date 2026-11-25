package com.autoservice.reception.dto.response;

import java.util.List;

public record CarHistoryResponse(
        CarResponse car,
        int totalVisits,
        List<VisitResponse> visits,
        List<PlateRecordResponse> plates
) {
}

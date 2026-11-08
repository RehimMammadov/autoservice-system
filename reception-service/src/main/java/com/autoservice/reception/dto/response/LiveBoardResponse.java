package com.autoservice.reception.dto.response;

import java.util.List;

public record LiveBoardResponse(
        CarsInServiceCounterResponse counter,
        List<BayResponse> bays
) {
}

package com.autoservice.reception.dto.request;

import com.autoservice.common.model.VisitType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateVisitRequest(

        @NotNull
        @Valid
        ClientRequest client,

        @NotNull
        @Valid
        CarRequest car,

        @Schema(description = "REPAIR needs a complaint, SERVICE needs at least one ordered work; default REPAIR")
        VisitType visitType,

        @Size(max = 500)
        @Schema(description = "Required for REPAIR, optional note for SERVICE")
        String complaint,

        @Size(max = 10)
        @Schema(description = "Works from the service catalog, only for SERVICE visits")
        List<@Valid OrderedWorkRequest> works
) {

    public VisitType type() {
        return visitType == null ? VisitType.REPAIR : visitType;
    }

    public List<OrderedWorkRequest> worksOrEmpty() {
        return works == null ? List.of() : works;
    }
}

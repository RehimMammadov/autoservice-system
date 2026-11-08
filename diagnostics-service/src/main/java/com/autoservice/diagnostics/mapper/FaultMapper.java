package com.autoservice.diagnostics.mapper;

import com.autoservice.diagnostics.dto.request.FaultPartRequest;
import com.autoservice.diagnostics.dto.response.FaultPartResponse;
import com.autoservice.diagnostics.dto.response.FaultResponse;
import com.autoservice.diagnostics.entity.Fault;
import com.autoservice.diagnostics.entity.FaultPart;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper
public interface FaultMapper {

    @Mapping(target = "mechanicId", source = "mechanic.id")
    @Mapping(target = "mechanicName", source = "mechanic.fullName")
    FaultResponse toResponse(Fault fault);

    List<FaultResponse> toResponses(List<Fault> faults);

    FaultPartResponse toPartResponse(FaultPart part);

    FaultPart toPart(FaultPartRequest request);
}

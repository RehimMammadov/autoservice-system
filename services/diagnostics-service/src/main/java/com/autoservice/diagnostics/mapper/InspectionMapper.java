package com.autoservice.diagnostics.mapper;

import com.autoservice.diagnostics.dto.response.InspectionResponse;
import com.autoservice.diagnostics.dto.response.InspectionSummaryResponse;
import com.autoservice.diagnostics.entity.Inspection;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(uses = FaultMapper.class)
public interface InspectionMapper {

    @Mapping(target = "inspectorId", source = "inspector.id")
    @Mapping(target = "inspectorName", source = "inspector.fullName")
    @Mapping(target = "faults", source = "faultsByPriority")
    InspectionResponse toResponse(Inspection inspection);

    @Mapping(target = "inspectorName", source = "inspector.fullName")
    InspectionSummaryResponse toSummary(Inspection inspection);

    List<InspectionSummaryResponse> toSummaries(List<Inspection> inspections);
}

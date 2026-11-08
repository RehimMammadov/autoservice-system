package com.autoservice.diagnostics.mapper;

import com.autoservice.diagnostics.dto.request.MechanicRequest;
import com.autoservice.diagnostics.dto.response.MechanicResponse;
import com.autoservice.diagnostics.entity.Mechanic;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface MechanicMapper {

    MechanicResponse toResponse(Mechanic mechanic, long workload);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    Mechanic toEntity(MechanicRequest request);
}

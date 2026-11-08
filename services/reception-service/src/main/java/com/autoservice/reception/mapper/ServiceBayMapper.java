package com.autoservice.reception.mapper;

import com.autoservice.reception.dto.response.BayResponse;
import com.autoservice.reception.entity.ServiceBay;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper
public interface ServiceBayMapper {

    @Mapping(target = "visitId", source = "currentVisit.id")
    @Mapping(target = "plateNumber", source = "currentVisit.car.plateNumber")
    @Mapping(target = "occupiedSince", source = "currentVisit.bayAssignedAt")
    BayResponse toResponse(ServiceBay bay);

    List<BayResponse> toResponses(List<ServiceBay> bays);
}

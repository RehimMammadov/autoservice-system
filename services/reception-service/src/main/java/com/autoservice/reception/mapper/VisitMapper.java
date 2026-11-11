package com.autoservice.reception.mapper;

import com.autoservice.reception.dto.response.ServiceWorkResponse;
import com.autoservice.reception.dto.response.VisitResponse;
import com.autoservice.reception.dto.response.VisitWorkResponse;
import com.autoservice.reception.entity.ServiceWork;
import com.autoservice.reception.entity.ServiceWorkPart;
import com.autoservice.reception.entity.Visit;
import com.autoservice.reception.entity.VisitWork;
import com.autoservice.reception.entity.VisitWorkPart;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper
public interface VisitMapper {

    @Mapping(target = "queuePosition", ignore = true)
    @Mapping(target = "clientId", source = "client.id")
    @Mapping(target = "clientName", source = "client.fullName")
    @Mapping(target = "clientPhone", source = "client.phone")
    @Mapping(target = "carId", source = "car.id")
    @Mapping(target = "plateNumber", source = "car.plateNumber")
    @Mapping(target = "brand", source = "car.brand")
    @Mapping(target = "model", source = "car.model")
    @Mapping(target = "bayId", source = "bay.id")
    @Mapping(target = "bayName", source = "bay.name")
    VisitResponse toResponse(Visit visit);

    List<VisitResponse> toResponses(List<Visit> visits);

    VisitWorkResponse toWorkResponse(VisitWork work);

    VisitWorkResponse.Part toPartResponse(VisitWorkPart part);

    ServiceWorkResponse toCatalogResponse(ServiceWork work);

    List<ServiceWorkResponse> toCatalogResponses(List<ServiceWork> works);

    ServiceWorkResponse.Slot toSlot(ServiceWorkPart part);
}

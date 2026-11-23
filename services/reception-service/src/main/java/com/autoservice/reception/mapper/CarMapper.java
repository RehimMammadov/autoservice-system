package com.autoservice.reception.mapper;

import com.autoservice.reception.dto.request.CarRequest;
import com.autoservice.reception.dto.response.CarResponse;
import com.autoservice.reception.entity.Car;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface CarMapper {

    @Mapping(target = "ownerId", source = "owner.id")
    @Mapping(target = "ownerName", source = "owner.fullName")
    CarResponse toResponse(Car car);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "owner", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "oilIntervalKm", ignore = true)
    Car toEntity(CarRequest request);
}

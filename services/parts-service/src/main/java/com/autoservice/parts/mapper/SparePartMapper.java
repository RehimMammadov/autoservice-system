package com.autoservice.parts.mapper;

import com.autoservice.parts.dto.request.SparePartRequest;
import com.autoservice.parts.dto.response.SparePartResponse;
import com.autoservice.parts.entity.SparePart;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import java.util.List;

@Mapper
public interface SparePartMapper {

    SparePartResponse toResponse(SparePart part);

    List<SparePartResponse> toResponses(List<SparePart> parts);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "reservedQuantity", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    SparePart toEntity(SparePartRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "reservedQuantity", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    void update(SparePartRequest request, @MappingTarget SparePart part);
}

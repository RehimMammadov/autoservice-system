package com.autoservice.parts.mapper;

import com.autoservice.parts.dto.request.SparePartRequest;
import com.autoservice.parts.dto.response.SparePartResponse;
import com.autoservice.parts.entity.SparePart;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.Collection;
import java.util.List;

@Mapper
public interface SparePartMapper {

    @Mapping(target = "group", expression = "java(part.getCategory().group())")
    @Mapping(target = "groupLabel", expression = "java(part.getCategory().group().label())")
    @Mapping(target = "categoryLabel", expression = "java(part.getCategory().label())")
    @Mapping(target = "supplierId", source = "supplier.id")
    @Mapping(target = "supplierName", source = "supplier.name")
    @Mapping(target = "orderedQuantity", ignore = true)
    SparePartResponse toResponse(SparePart part);

    List<SparePartResponse> toResponses(Collection<SparePart> parts);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "reservedQuantity", ignore = true)
    @Mapping(target = "analogs", ignore = true)
    @Mapping(target = "supplier", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    void update(SparePartRequest request, @MappingTarget SparePart part);
}

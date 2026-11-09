package com.autoservice.parts.mapper;

import com.autoservice.parts.dto.response.SupplierOfferResponse;
import com.autoservice.parts.dto.response.SupplierOrderResponse;
import com.autoservice.parts.dto.response.SupplierResponse;
import com.autoservice.parts.entity.Supplier;
import com.autoservice.parts.entity.SupplierOffer;
import com.autoservice.parts.entity.SupplierOrder;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper
public interface SupplierMapper {

    SupplierResponse toResponse(Supplier supplier);

    List<SupplierResponse> toResponses(List<Supplier> suppliers);

    @Mapping(target = "supplierId", source = "supplier.id")
    @Mapping(target = "supplierName", source = "supplier.name")
    @Mapping(target = "supplierActive", source = "supplier.active")
    SupplierOfferResponse toOfferResponse(SupplierOffer offer);

    List<SupplierOfferResponse> toOfferResponses(List<SupplierOffer> offers);

    @Mapping(target = "partId", source = "part.id")
    @Mapping(target = "partNumber", source = "part.partNumber")
    @Mapping(target = "partName", source = "part.name")
    @Mapping(target = "supplierId", source = "supplier.id")
    @Mapping(target = "supplierName", source = "supplier.name")
    SupplierOrderResponse toResponse(SupplierOrder order);

    List<SupplierOrderResponse> toOrderResponses(List<SupplierOrder> orders);
}

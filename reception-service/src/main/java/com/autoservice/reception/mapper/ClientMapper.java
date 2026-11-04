package com.autoservice.reception.mapper;

import com.autoservice.reception.dto.request.ClientRequest;
import com.autoservice.reception.dto.response.ClientResponse;
import com.autoservice.reception.entity.Client;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper
public interface ClientMapper {

    ClientResponse toResponse(Client client);

    List<ClientResponse> toResponses(List<Client> clients);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    Client toEntity(ClientRequest request);
}

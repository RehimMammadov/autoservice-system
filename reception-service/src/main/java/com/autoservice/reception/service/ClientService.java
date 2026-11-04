package com.autoservice.reception.service;

import com.autoservice.reception.dto.request.ClientRequest;
import com.autoservice.reception.dto.response.ClientResponse;
import com.autoservice.reception.entity.Client;
import com.autoservice.reception.exception.NotFoundException;
import com.autoservice.reception.mapper.ClientMapper;
import com.autoservice.reception.repository.ClientRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ClientService {

    private final ClientRepository clientRepository;
    private final ClientMapper clientMapper;

    @Transactional
    public Client findOrCreate(ClientRequest request) {
        return clientRepository.findByPhone(request.phone())
                .orElseGet(() -> {
                    Client client = clientRepository.save(clientMapper.toEntity(request));
                    log.info("New client registered: id={}, phone={}", client.getId(), client.getPhone());
                    return client;
                });
    }

    @Transactional(readOnly = true)
    public List<ClientResponse> findAll() {
        return clientMapper.toResponses(clientRepository.findAll(Sort.by("fullName")));
    }

    @Transactional(readOnly = true)
    public ClientResponse findById(Long id) {
        return clientRepository.findById(id)
                .map(clientMapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Client " + id + " not found"));
    }
}

package com.autoservice.reception.service;

import com.autoservice.reception.dto.request.ClientRequest;
import com.autoservice.reception.dto.response.ClientResponse;
import com.autoservice.reception.dto.response.ClientSummaryResponse;
import com.autoservice.reception.entity.Car;
import com.autoservice.reception.entity.Client;
import com.autoservice.reception.exception.ConflictException;
import com.autoservice.reception.exception.NotFoundException;
import com.autoservice.reception.mapper.ClientMapper;
import com.autoservice.reception.repository.CarRepository;
import com.autoservice.reception.repository.ClientRepository;
import com.autoservice.reception.repository.VisitRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ClientService {

    private final ClientRepository clientRepository;
    private final ClientMapper clientMapper;
    private final CarRepository carRepository;
    private final VisitRepository visitRepository;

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
        return clientMapper.toResponse(get(id));
    }

    @Transactional(readOnly = true)
    public List<ClientSummaryResponse> overview() {
        Map<Long, Car> carsById = new HashMap<>();
        Map<Long, Map<Long, ClientSummaryResponse.CarBrief>> carsByClient = new HashMap<>();
        for (Car car : carRepository.findAllByOrderByPlateNumberAsc()) {
            carsById.put(car.getId(), car);
            addCar(carsByClient, car.getOwner().getId(), car);
        }
        Map<Long, Long> visits = new HashMap<>();
        Map<Long, Instant> lastVisit = new HashMap<>();
        for (Object[] row : visitRepository.visitStatsByClientAndCar()) {
            Long clientId = (Long) row[0];
            Car car = carsById.get((Long) row[1]);
            if (car != null) {
                addCar(carsByClient, clientId, car);
            }
            visits.merge(clientId, (Long) row[2], Long::sum);
            lastVisit.merge(clientId, (Instant) row[3], (first, second) -> first.isAfter(second) ? first : second);
        }
        Comparator<ClientSummaryResponse> byLastVisit = Comparator.comparing(ClientSummaryResponse::lastVisitAt,
                Comparator.nullsLast(Comparator.reverseOrder()));
        return clientRepository.findAll(Sort.by("fullName")).stream()
                .map(client -> new ClientSummaryResponse(client.getId(), client.getFullName(), client.getPhone(),
                        client.getEmail(), client.getCreatedAt(),
                        List.copyOf(carsByClient.getOrDefault(client.getId(), Map.of()).values()),
                        visits.getOrDefault(client.getId(), 0L), lastVisit.get(client.getId())))
                .sorted(byLastVisit.thenComparing(ClientSummaryResponse::fullName))
                .toList();
    }

    @Transactional
    public ClientResponse update(Long id, ClientRequest request) {
        Client client = get(id);
        String phone = request.phone().trim();
        clientRepository.findByPhone(phone)
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw new ConflictException("Phone " + phone + " already belongs to client " + other.getFullName());
                });
        client.setFullName(request.fullName().trim());
        client.setPhone(phone);
        client.setEmail(request.email() == null || request.email().isBlank() ? null : request.email().trim());
        log.info("Client {} contact updated", id);
        return clientMapper.toResponse(client);
    }

    Client get(Long id) {
        return clientRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Client " + id + " not found"));
    }

    private void addCar(Map<Long, Map<Long, ClientSummaryResponse.CarBrief>> carsByClient, Long clientId, Car car) {
        carsByClient.computeIfAbsent(clientId, ignored -> new LinkedHashMap<>())
                .putIfAbsent(car.getId(), new ClientSummaryResponse.CarBrief(car.getId(), car.getPlateNumber(),
                        car.getBrand(), car.getModel()));
    }
}

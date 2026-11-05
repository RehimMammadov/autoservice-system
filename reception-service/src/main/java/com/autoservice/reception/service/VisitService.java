package com.autoservice.reception.service;

import com.autoservice.common.event.car.CarArrivedEvent;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.common.model.VisitStatus;
import com.autoservice.reception.dto.request.CreateVisitRequest;
import com.autoservice.reception.dto.response.CarHistoryResponse;
import com.autoservice.reception.dto.response.CarsInServiceResponse;
import com.autoservice.reception.dto.response.VisitResponse;
import com.autoservice.reception.entity.Car;
import com.autoservice.reception.entity.Client;
import com.autoservice.reception.entity.Visit;
import com.autoservice.reception.exception.ConflictException;
import com.autoservice.reception.exception.NotFoundException;
import com.autoservice.reception.mapper.CarMapper;
import com.autoservice.reception.mapper.VisitMapper;
import com.autoservice.reception.repository.VisitRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class VisitService {

    private final VisitRepository visitRepository;
    private final ClientService clientService;
    private final CarService carService;
    private final VisitMapper visitMapper;
    private final CarMapper carMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final BayAssignmentService bayAssignmentService;

    @Transactional
    public VisitResponse registerArrival(CreateVisitRequest request) {
        Client client = clientService.findOrCreate(request.client());
        Car car = carService.registerOrUpdate(request.car(), client);

        if (visitRepository.existsByCarIdAndStatusNot(car.getId(), VisitStatus.RELEASED)) {
            throw new ConflictException("Car " + car.getPlateNumber() + " is already in service");
        }

        Visit visit = new Visit();
        visit.setCar(car);
        visit.setClient(client);
        visit.setComplaint(request.complaint().trim());
        visit.setMileage(car.getMileage());
        visit.setStatus(VisitStatus.WAITING_BAY);
        Visit saved = visitRepository.save(visit);

        log.info("Car {} arrived: visit {} registered with status {}",
                car.getPlateNumber(), saved.getId(), saved.getStatus());

        eventPublisher.publishEvent(CarArrivedEvent.of(
                MDC.get(MessageHeaders.MDC_CORRELATION_ID),
                saved.getId(),
                client.getId(),
                car.getPlateNumber(),
                car.getVin(),
                car.getBrand(),
                car.getModel(),
                saved.getMileage(),
                saved.getComplaint()));

        bayAssignmentService.assignOnArrival(saved);

        return visitMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<VisitResponse> findAll(VisitStatus status) {
        List<Visit> visits = status == null
                ? visitRepository.findAllByOrderByArrivedAtDesc()
                : visitRepository.findByStatusOrderByArrivedAtDesc(status);
        return visitMapper.toResponses(visits);
    }

    @Transactional(readOnly = true)
    public VisitResponse findById(Long id) {
        return visitRepository.findWithDetailsById(id)
                .map(visitMapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Visit " + id + " not found"));
    }

    @Transactional(readOnly = true)
    public CarsInServiceResponse findCarsInService() {
        List<VisitResponse> visits = visitMapper.toResponses(
                visitRepository.findByStatusNotOrderByArrivedAtAsc(VisitStatus.RELEASED));
        return new CarsInServiceResponse(visits.size(), visits);
    }

    @Transactional(readOnly = true)
    public CarHistoryResponse findCarHistory(String plateNumber) {
        Car car = carService.getByPlate(plateNumber);
        List<VisitResponse> visits = visitMapper.toResponses(
                visitRepository.findByCarPlateNumberOrderByArrivedAtDesc(car.getPlateNumber()));
        return new CarHistoryResponse(carMapper.toResponse(car), visits.size(), visits);
    }
}

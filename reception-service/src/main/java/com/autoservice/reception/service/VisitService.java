package com.autoservice.reception.service;

import com.autoservice.common.event.car.CarArrivedEvent;
import com.autoservice.common.event.car.CarReleasedEvent;
import com.autoservice.common.event.car.VisitCancelledEvent;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.common.model.VisitStatus;
import com.autoservice.reception.dto.request.CancelVisitRequest;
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
import com.autoservice.reception.messaging.BayMapChangedEvent;
import com.autoservice.reception.repository.VisitRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class VisitService {

    private static final Set<VisitStatus> CANCELLABLE = EnumSet.of(VisitStatus.WAITING_BAY, VisitStatus.WAITING_INSPECTION);
    private static final Set<VisitStatus> RELEASABLE = EnumSet.of(VisitStatus.READY, VisitStatus.REJECTED_BY_CLIENT);

    private final VisitRepository visitRepository;
    private final ClientService clientService;
    private final CarService carService;
    private final VisitMapper visitMapper;
    private final CarMapper carMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final BayAssignmentService bayAssignmentService;
    private final QueueService queueService;

    @Transactional
    public VisitResponse registerArrival(CreateVisitRequest request) {
        Client client = clientService.findOrCreate(request.client());
        Car car = carService.registerOrUpdate(request.car(), client);

        if (visitRepository.existsByCarIdAndStatusNotIn(car.getId(), VisitStatus.CLOSED)) {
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
                correlationId(),
                saved.getId(),
                client.getId(),
                car.getPlateNumber(),
                car.getVin(),
                car.getBrand(),
                car.getModel(),
                saved.getMileage(),
                saved.getComplaint()));

        bayAssignmentService.assignOnArrival(saved);

        return withQueuePosition(visitMapper.toResponse(saved));
    }

    @Transactional
    public VisitResponse cancel(Long id, CancelVisitRequest request) {
        Visit visit = getForUpdate(id);
        if (!CANCELLABLE.contains(visit.getStatus())) {
            throw new ConflictException("Visit " + id + " cannot be cancelled in status " + visit.getStatus()
                    + ", only before inspection starts");
        }

        String reason = request.reason().trim();
        visit.setStatus(VisitStatus.CANCELLED);
        visit.setCancelReason(reason);
        visit.setReleasedAt(Instant.now());
        log.info("Visit {} for car {} cancelled: {}", id, visit.getCar().getPlateNumber(), reason);

        Long bayId = visit.getBay() != null ? visit.getBay().getId() : null;
        eventPublisher.publishEvent(VisitCancelledEvent.of(
                correlationId(), visit.getId(), visit.getCar().getPlateNumber(), bayId, reason));

        bayAssignmentService.releaseBay(visit);
        return visitMapper.toResponse(visit);
    }

    @Transactional
    public VisitResponse release(Long id) {
        Visit visit = getForUpdate(id);
        if (!RELEASABLE.contains(visit.getStatus())) {
            throw new ConflictException("Visit " + id + " cannot be released in status " + visit.getStatus()
                    + ", car must be READY or REJECTED_BY_CLIENT");
        }

        visit.setStatus(VisitStatus.RELEASED);
        visit.setReleasedAt(Instant.now());
        log.info("Car {} released to client (visit {})", visit.getCar().getPlateNumber(), id);

        Long bayId = visit.getBay() != null ? visit.getBay().getId() : null;
        eventPublisher.publishEvent(CarReleasedEvent.of(
                correlationId(), visit.getId(), visit.getCar().getPlateNumber(), bayId));

        bayAssignmentService.releaseBay(visit);
        return visitMapper.toResponse(visit);
    }

    @Transactional
    public void markInspected(Long visitId, int faultCount) {
        Visit visit = getForUpdate(visitId);
        if (visit.getStatus() != VisitStatus.WAITING_INSPECTION) {
            log.warn("Diagnosis completed for visit {} ignored: visit is {}", visitId, visit.getStatus());
            return;
        }
        visit.setStatus(VisitStatus.INSPECTED);
        log.info("Car {} inspected (visit {}): {} fault(s) found",
                visit.getCar().getPlateNumber(), visitId, faultCount);
        eventPublisher.publishEvent(new BayMapChangedEvent(visit.getBay() != null ? visit.getBay().getId() : null));
    }

    @Transactional(readOnly = true)
    public List<VisitResponse> findAll(VisitStatus status) {
        List<Visit> visits = status == null
                ? visitRepository.findAllByOrderByArrivedAtDesc()
                : visitRepository.findByStatusOrderByArrivedAtDesc(status);
        return withQueuePositions(visitMapper.toResponses(visits));
    }

    @Transactional(readOnly = true)
    public VisitResponse findById(Long id) {
        return visitRepository.findWithDetailsById(id)
                .map(visitMapper::toResponse)
                .map(this::withQueuePosition)
                .orElseThrow(() -> new NotFoundException("Visit " + id + " not found"));
    }

    @Transactional(readOnly = true)
    public CarsInServiceResponse findCarsInService() {
        List<VisitResponse> visits = withQueuePositions(visitMapper.toResponses(
                visitRepository.findByStatusNotInOrderByArrivedAtAsc(VisitStatus.CLOSED)));
        return new CarsInServiceResponse(visits.size(), visits);
    }

    @Transactional(readOnly = true)
    public CarHistoryResponse findCarHistory(String plateNumber) {
        Car car = carService.getByPlate(plateNumber);
        List<VisitResponse> visits = withQueuePositions(visitMapper.toResponses(
                visitRepository.findByCarPlateNumberOrderByArrivedAtDesc(car.getPlateNumber())));
        return new CarHistoryResponse(carMapper.toResponse(car), visits.size(), visits);
    }

    private Visit getForUpdate(Long id) {
        return visitRepository.findForUpdateById(id)
                .orElseThrow(() -> new NotFoundException("Visit " + id + " not found"));
    }

    private VisitResponse withQueuePosition(VisitResponse visit) {
        if (visit.status() != VisitStatus.WAITING_BAY) {
            return visit;
        }
        return visit.withQueuePosition(queueService.positions().get(visit.id()));
    }

    private List<VisitResponse> withQueuePositions(List<VisitResponse> visits) {
        if (visits.stream().noneMatch(visit -> visit.status() == VisitStatus.WAITING_BAY)) {
            return visits;
        }
        Map<Long, Integer> positions = queueService.positions();
        return visits.stream()
                .map(visit -> visit.withQueuePosition(positions.get(visit.id())))
                .toList();
    }

    private String correlationId() {
        return MDC.get(MessageHeaders.MDC_CORRELATION_ID);
    }
}

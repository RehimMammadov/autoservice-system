package com.autoservice.reception.service;

import com.autoservice.common.event.car.CarArrivedEvent;
import com.autoservice.common.event.car.CarReleasedEvent;
import com.autoservice.common.event.car.VisitCancelledEvent;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.common.model.VisitStatus;
import com.autoservice.reception.dto.request.CancelVisitRequest;
import com.autoservice.reception.dto.request.CreateVisitRequest;
import com.autoservice.reception.dto.response.CarHistoryResponse;
import com.autoservice.reception.dto.response.ClientHistoryResponse;
import com.autoservice.reception.dto.response.CarsInServiceResponse;
import com.autoservice.reception.dto.response.VisitResponse;
import com.autoservice.reception.entity.Car;
import com.autoservice.reception.entity.Client;
import com.autoservice.reception.entity.Visit;
import com.autoservice.reception.entity.VisitWork;
import com.autoservice.reception.config.MaintenanceProperties;
import com.autoservice.reception.maintenance.MaintenanceReminderService;
import com.autoservice.reception.maintenance.MaintenanceService;
import com.autoservice.reception.exception.ConflictException;
import com.autoservice.reception.exception.NotFoundException;
import com.autoservice.reception.mapper.CarMapper;
import com.autoservice.reception.mapper.ClientMapper;
import com.autoservice.reception.mapper.VisitMapper;
import com.autoservice.reception.messaging.BayMapChangedEvent;
import com.autoservice.reception.repository.CarRepository;
import com.autoservice.reception.repository.VisitRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class VisitService {

    private static final Set<VisitStatus> CANCELLABLE = EnumSet.of(VisitStatus.WAITING_BAY, VisitStatus.WAITING_INSPECTION);
    private static final Set<VisitStatus> RELEASABLE = EnumSet.of(VisitStatus.READY, VisitStatus.REJECTED_BY_CLIENT);
    private static final Set<VisitStatus> AWAITING_DIAGNOSIS = EnumSet.of(VisitStatus.WAITING_INSPECTION);
    private static final Set<VisitStatus> AWAITING_DECISION = EnumSet.of(VisitStatus.INSPECTED, VisitStatus.WAITING_APPROVAL);

    private final VisitRepository visitRepository;
    private final ClientService clientService;
    private final CarService carService;
    private final VisitMapper visitMapper;
    private final CarMapper carMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final BayAssignmentService bayAssignmentService;
    private final QueueService queueService;
    private final ServiceWorkService serviceWorkService;
    private final CarRepository carRepository;
    private final ClientMapper clientMapper;
    private final MaintenanceService maintenanceService;
    private final MaintenanceReminderService reminderService;
    private final MaintenanceProperties maintenanceProperties;

    @Transactional
    public VisitResponse registerArrival(CreateVisitRequest request) {
        List<VisitWork> works = serviceWorkService.resolve(request);
        Client client = clientService.findOrCreate(request.client());
        Car car = carService.registerOrUpdate(request.car(), client);
        maintenanceService.saveRecords(car, request.car().lastDoneOrEmpty());

        if (visitRepository.existsByCarIdAndStatusNotIn(car.getId(), VisitStatus.CLOSED)) {
            throw new ConflictException("Car " + car.getPlateNumber() + " is already in service");
        }

        Visit visit = new Visit();
        visit.setCar(car);
        visit.setClient(client);
        visit.setVisitType(request.type());
        visit.setComplaint(request.complaint() == null || request.complaint().isBlank()
                ? null : request.complaint().trim());
        works.forEach(visit::addWork);
        visit.setMileage(car.getMileage());
        visit.setPlateNumber(car.getPlateNumber());
        visit.setStatus(VisitStatus.WAITING_BAY);
        Visit saved = visitRepository.save(visit);

        log.info("Car {} arrived: visit {} registered with status {}",
                car.getPlateNumber(), saved.getId(), saved.getStatus());

        long visitCount = visitRepository.countByClientIdAndStatusNot(client.getId(), VisitStatus.CANCELLED);
        eventPublisher.publishEvent(CarArrivedEvent.of(
                correlationId(),
                saved.getId(),
                new CarArrivedEvent.ClientInfo(client.getId(), client.getFullName(), client.getPhone(),
                        client.getEmail(), visitCount),
                new CarArrivedEvent.CarInfo(car.getPlateNumber(), car.getVin(), car.getBrand(), car.getModel(),
                        car.getManufactureYear(), saved.getMileage(), car.getFuelType(), car.getEngineVolume(),
                        car.getEnginePower()),
                saved.getComplaint(),
                saved.getVisitType(),
                saved.getWorks().stream().map(this::toOrderedWork).toList()));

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
        if (!visit.isPaid()) {
            throw new ConflictException(visit.getInvoiceNumber() == null
                    ? "Car " + visit.getCar().getPlateNumber() + " cannot be released: the invoice is not issued yet"
                    : "Car " + visit.getCar().getPlateNumber() + " cannot be released: invoice "
                            + visit.getInvoiceNumber() + " is " + visit.getInvoiceStatus() + ", amount due "
                            + visit.getAmountDue());
        }

        visit.setStatus(VisitStatus.RELEASED);
        visit.setReleasedAt(Instant.now());
        log.info("Car {} released to client (visit {})", visit.getCar().getPlateNumber(), id);

        Long bayId = visit.getBay() != null ? visit.getBay().getId() : null;
        eventPublisher.publishEvent(CarReleasedEvent.of(
                correlationId(), visit.getId(), visit.getCar().getPlateNumber(), bayId));

        bayAssignmentService.releaseBay(visit);
        if (maintenanceProperties.remindOnRelease()) {
            reminderService.remind(visit.getCar());
        }
        return visitMapper.toResponse(visit);
    }

    @Transactional
    public void onDiagnosisCompleted(Long visitId, int faultCount) {
        VisitStatus target = faultCount == 0 ? VisitStatus.READY : VisitStatus.INSPECTED;
        moveByRepairEvent(visitId, AWAITING_DIAGNOSIS, target, null,
                "inspected, " + faultCount + " fault(s) found");
    }

    @Transactional
    public void onEstimateSent(Long visitId) {
        moveByRepairEvent(visitId, EnumSet.of(VisitStatus.INSPECTED), VisitStatus.WAITING_APPROVAL, null,
                "estimate sent to the client");
    }

    @Transactional
    public void onEstimateDecided(Long visitId, boolean rejectedByClient, Instant estimatedReadyAt) {
        if (rejectedByClient) {
            moveByRepairEvent(visitId, AWAITING_DECISION, VisitStatus.REJECTED_BY_CLIENT, null,
                    "client rejected every fault");
            return;
        }
        moveByRepairEvent(visitId, AWAITING_DECISION, VisitStatus.WAITING_PARTS, estimatedReadyAt,
                "client approved the estimate, waiting for parts");
    }

    @Transactional
    public void onRepairStarted(Long visitId, Instant estimatedReadyAt) {
        moveByRepairEvent(visitId, EnumSet.of(VisitStatus.WAITING_PARTS), VisitStatus.IN_REPAIR, estimatedReadyAt,
                "repair started");
    }

    @Transactional
    public void onRepairCompleted(Long visitId) {
        getForUpdate(visitId).setPaymentRequired(true);
        moveByRepairEvent(visitId, EnumSet.of(VisitStatus.IN_REPAIR), VisitStatus.READY, null,
                "repair completed, car is ready");
    }

    @Transactional
    public void onInvoiceStatusChanged(Long visitId, String invoiceNumber, String status, BigDecimal amountDue) {
        Visit visit = getForUpdate(visitId);
        visit.setPaymentRequired(true);
        visit.setInvoiceNumber(invoiceNumber);
        visit.setInvoiceStatus(status);
        visit.setAmountDue(amountDue);
        log.info("Invoice {} of visit {} ({}) is {}, amount due {}", invoiceNumber, visitId,
                visit.getCar().getPlateNumber(), status, amountDue);
        eventPublisher.publishEvent(new BayMapChangedEvent(visit.getBay() != null ? visit.getBay().getId() : null));
    }

    private void moveByRepairEvent(Long visitId, Set<VisitStatus> expected, VisitStatus target,
                                   Instant estimatedReadyAt, String description) {
        Visit visit = getForUpdate(visitId);
        if (!expected.contains(visit.getStatus())) {
            log.warn("Visit {} is {}, expected one of {}: transition to {} ignored",
                    visitId, visit.getStatus(), expected, target);
            return;
        }
        VisitStatus previous = visit.getStatus();
        visit.setStatus(target);
        if (estimatedReadyAt != null) {
            visit.setEstimatedReadyAt(estimatedReadyAt);
        }
        log.info("Car {} (visit {}) {}: {} -> {}{}", visit.getCar().getPlateNumber(), visitId, description,
                previous, target, estimatedReadyAt != null ? ", estimated ready at " + estimatedReadyAt : "");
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
                visitRepository.findByCarIdOrderByArrivedAtDesc(car.getId())));
        return new CarHistoryResponse(carMapper.toResponse(car), visits.size(), visits, carService.plateHistory(car));
    }

    private CarArrivedEvent.OrderedWork toOrderedWork(VisitWork work) {
        return new CarArrivedEvent.OrderedWork(work.getCode(), work.getTitle(), work.getCategory(), work.getLaborHours(),
                work.getParts().stream()
                        .map(part -> new CarArrivedEvent.OrderedPart(part.getPartNumber(), part.getPartName(),
                                part.getQuantity()))
                        .toList());
    }

    @Transactional(readOnly = true)
    public ClientHistoryResponse findClientHistory(Long clientId) {
        Client client = clientService.get(clientId);
        List<Visit> visits = visitRepository.findByClientIdOrderByArrivedAtDesc(clientId);
        Map<Long, Car> cars = new LinkedHashMap<>();
        carRepository.findByOwnerIdOrderByPlateNumberAsc(clientId).forEach(car -> cars.put(car.getId(), car));
        visits.forEach(visit -> cars.putIfAbsent(visit.getCar().getId(), visit.getCar()));
        List<VisitResponse> responses = withQueuePositions(visitMapper.toResponses(visits));
        return new ClientHistoryResponse(clientMapper.toResponse(client),
                cars.values().stream().map(carMapper::toResponse).toList(),
                visits.stream().filter(visit -> visit.getStatus() != VisitStatus.CANCELLED).count(), responses);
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

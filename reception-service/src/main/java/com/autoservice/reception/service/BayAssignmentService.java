package com.autoservice.reception.service;

import com.autoservice.common.event.car.CarAssignedToBayEvent;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.common.model.VisitStatus;
import com.autoservice.reception.entity.ServiceBay;
import com.autoservice.reception.entity.Visit;
import com.autoservice.reception.model.BayStatus;
import com.autoservice.reception.repository.ServiceBayRepository;
import com.autoservice.reception.repository.VisitRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class BayAssignmentService {

    private final ServiceBayRepository bayRepository;
    private final VisitRepository visitRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void assignOnArrival(Visit visit) {
        bayRepository.findFirstByStatusOrderByIdAsc(BayStatus.FREE)
                .ifPresentOrElse(
                        bay -> assign(bay, visit),
                        () -> log.info("No free bay: car {} is waiting in queue (visit {})",
                                visit.getCar().getPlateNumber(), visit.getId()));
    }

    @Transactional
    public int assignWaitingVisits() {
        int assigned = 0;
        while (true) {
            Optional<ServiceBay> bay = bayRepository.findFirstByStatusOrderByIdAsc(BayStatus.FREE);
            if (bay.isEmpty()) {
                break;
            }
            Optional<Visit> visit = visitRepository.findFirstByStatusOrderByArrivedAtAscIdAsc(VisitStatus.WAITING_BAY);
            if (visit.isEmpty()) {
                break;
            }
            assign(bay.get(), visit.get());
            assigned++;
        }
        return assigned;
    }

    @Transactional
    public Long releaseBay(Visit visit) {
        ServiceBay bay = visit.getBay();
        if (bay == null || bay.getCurrentVisit() == null || !bay.getCurrentVisit().getId().equals(visit.getId())) {
            return null;
        }
        bay.free();
        bayRepository.flush();
        log.info("{} is free: car {} left (visit {})", bay.getName(), visit.getCar().getPlateNumber(), visit.getId());

        int assigned = assignWaitingVisits();
        if (assigned == 0) {
            log.info("{} stays free: waiting queue is empty", bay.getName());
        }
        return bay.getId();
    }

    private void assign(ServiceBay bay, Visit visit) {
        bay.occupy(visit);
        visit.setBay(bay);
        visit.setBayAssignedAt(Instant.now());
        visit.setStatus(VisitStatus.WAITING_INSPECTION);
        bayRepository.flush();

        String plateNumber = visit.getCar().getPlateNumber();
        log.info("Car {} assigned to {} (visit {})", plateNumber, bay.getName(), visit.getId());

        eventPublisher.publishEvent(CarAssignedToBayEvent.of(
                MDC.get(MessageHeaders.MDC_CORRELATION_ID),
                visit.getId(),
                plateNumber,
                bay.getId(),
                bay.getName()));
    }
}

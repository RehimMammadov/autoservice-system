package com.autoservice.diagnostics.service;

import com.autoservice.common.event.car.CarArrivedEvent;
import com.autoservice.common.event.car.CarAssignedToBayEvent;
import com.autoservice.common.event.car.CarReleasedEvent;
import com.autoservice.common.event.car.VisitCancelledEvent;
import com.autoservice.diagnostics.entity.ReceptionVisit;
import com.autoservice.diagnostics.repository.ReceptionVisitRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CarEventHandler {

    private static final String UNKNOWN_COMPLAINT = "Complaint not received from reception";

    private final ReceptionVisitRepository receptionVisitRepository;
    private final InspectionService inspectionService;

    @Transactional
    public void onArrived(CarArrivedEvent event) {
        if (receptionVisitRepository.existsById(event.visitId())) {
            return;
        }
        receptionVisitRepository.save(ReceptionVisit.from(event));
        log.info("Visit {} ({}) registered for diagnostics: {}", event.visitId(), event.plateNumber(), event.complaint());
    }

    @Transactional
    public void onAssignedToBay(CarAssignedToBayEvent event) {
        receptionVisitRepository.findById(event.visitId())
                .ifPresent(visit -> visit.setBayName(event.bayName()));
        String complaint = receptionVisitRepository.findById(event.visitId())
                .map(ReceptionVisit::getComplaint)
                .orElse(UNKNOWN_COMPLAINT);
        inspectionService.startForVisit(event.visitId(), event.plateNumber(), complaint, null)
                .ifPresentOrElse(
                        inspection -> log.info("Car {} is in {}: inspection {} started automatically",
                                event.plateNumber(), event.bayName(), inspection.getId()),
                        () -> log.info("Inspection for visit {} already exists, nothing to start", event.visitId()));
    }

    @Transactional
    public void onCancelled(VisitCancelledEvent event) {
        inspectionService.cancelForVisit(event.visitId(), event.reason());
    }

    @Transactional
    public void onReleased(CarReleasedEvent event) {
        receptionVisitRepository.findById(event.visitId())
                .ifPresent(visit -> visit.setReleasedAt(event.occurredAt()));
        inspectionService.closeForVisit(event.visitId());
    }
}

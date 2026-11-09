package com.autoservice.diagnostics.service;

import com.autoservice.common.event.parts.PartsArrivedEvent;
import com.autoservice.common.event.parts.PartsConsumedEvent;
import com.autoservice.common.event.parts.PartsReleasedEvent;
import com.autoservice.common.event.parts.PartsReservedEvent;
import com.autoservice.common.event.parts.PartsUnavailableEvent;
import com.autoservice.common.event.parts.PricedPartLine;
import com.autoservice.diagnostics.entity.VisitPart;
import com.autoservice.diagnostics.model.InspectionStatus;
import com.autoservice.diagnostics.model.VisitPartStatus;
import com.autoservice.diagnostics.repository.InspectionRepository;
import com.autoservice.diagnostics.repository.VisitPartRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class PartsEventHandler {

    private static final Set<InspectionStatus> WAITING_FOR_PARTS =
            EnumSet.of(InspectionStatus.COMPLETED, InspectionStatus.APPROVED);

    private final InspectionRepository inspectionRepository;
    private final VisitPartRepository visitPartRepository;
    private final PartsStatusEvaluator partsStatusEvaluator;
    private final BillingNotifier billingNotifier;

    @Transactional
    public void onReserved(PartsReservedEvent event) {
        save(event.visitId(), event.parts(), VisitPartStatus.RESERVED);
        refreshPartsStatus(event.visitId());
    }

    @Transactional
    public void onUnavailable(PartsUnavailableEvent event) {
        save(event.visitId(), event.reservedParts(), VisitPartStatus.RESERVED);
        save(event.visitId(), event.missingParts(), VisitPartStatus.MISSING);
        log.warn("Visit {} is waiting for parts: {}", event.visitId(),
                event.missingParts().stream().map(PricedPartLine::partNumber).toList());
        refreshPartsStatus(event.visitId());
    }

    @Transactional
    public void onArrived(PartsArrivedEvent event) {
        save(event.visitId(), event.parts(), VisitPartStatus.RESERVED);
        log.info("Parts arrived from supplier for visit {}: {}{}", event.visitId(),
                event.parts().stream().map(line -> line.partNumber() + " x" + line.quantity()).toList(),
                event.fullyReserved() ? ", everything is reserved now" : ", still waiting for other parts");
        refreshPartsStatus(event.visitId());
    }

    @Transactional
    public void onReleased(PartsReleasedEvent event) {
        for (PricedPartLine line : event.releasedParts()) {
            visitPartRepository.findByVisitIdAndPartNumber(event.visitId(), line.partNumber()).ifPresent(part -> {
                int left = part.getQuantity() - line.quantity();
                if (left > 0) {
                    part.setQuantity(left);
                } else {
                    visitPartRepository.delete(part);
                }
            });
        }
        log.info("Parts of visit {} released ({}): {}", event.visitId(), event.reason(),
                event.releasedParts().stream().map(line -> line.partNumber() + " x" + line.quantity()).toList());
        visitPartRepository.flush();
        refreshPartsStatus(event.visitId());
    }

    @Transactional
    public void onConsumed(PartsConsumedEvent event) {
        visitPartRepository.findByVisitIdOrderByPartNumberAsc(event.visitId())
                .forEach(part -> part.setStatus(VisitPartStatus.CONSUMED));
        log.info("Parts of visit {} written off after repair: {}", event.visitId(),
                event.consumedParts().stream().map(line -> line.partNumber() + " x" + line.quantity()).toList());
    }

    private void save(Long visitId, List<PricedPartLine> lines, VisitPartStatus status) {
        for (PricedPartLine line : lines) {
            VisitPart part = visitPartRepository.findByVisitIdAndPartNumber(visitId, line.partNumber())
                    .orElseGet(VisitPart::new);
            part.setVisitId(visitId);
            part.setPartNumber(line.partNumber());
            part.setPartName(line.partName());
            part.setQuantity(line.quantity());
            part.setUnitPrice(line.unitPrice());
            part.setStatus(status);
            visitPartRepository.save(part);
        }
        visitPartRepository.flush();
    }

    private void refreshPartsStatus(Long visitId) {
        inspectionRepository.findForUpdateByVisitId(visitId)
                .filter(inspection -> WAITING_FOR_PARTS.contains(inspection.getStatus()))
                .ifPresentOrElse(inspection -> {
                    inspection.setPartsStatus(partsStatusEvaluator.evaluate(inspection));
                    log.info("Parts for visit {} are {}", visitId, inspection.getPartsStatus());
                    billingNotifier.sendEstimateIfReady(inspection);
                }, () -> log.info("Parts of visit {} recorded, inspection is not waiting for parts", visitId));
    }
}

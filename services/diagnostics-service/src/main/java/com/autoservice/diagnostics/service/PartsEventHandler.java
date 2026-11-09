package com.autoservice.diagnostics.service;

import com.autoservice.common.event.parts.PartsReservedEvent;
import com.autoservice.common.event.parts.PartsUnavailableEvent;
import com.autoservice.common.event.parts.PricedPartLine;
import com.autoservice.diagnostics.entity.VisitPart;
import com.autoservice.diagnostics.model.InspectionStatus;
import com.autoservice.diagnostics.model.PartsStatus;
import com.autoservice.diagnostics.model.VisitPartStatus;
import com.autoservice.diagnostics.repository.InspectionRepository;
import com.autoservice.diagnostics.repository.VisitPartRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PartsEventHandler {

    private final InspectionRepository inspectionRepository;
    private final VisitPartRepository visitPartRepository;

    @Transactional
    public void onReserved(PartsReservedEvent event) {
        save(event.visitId(), event.parts(), VisitPartStatus.RESERVED);
        updatePartsStatus(event.visitId(), PartsStatus.RESERVED);
    }

    @Transactional
    public void onUnavailable(PartsUnavailableEvent event) {
        save(event.visitId(), event.reservedParts(), VisitPartStatus.RESERVED);
        save(event.visitId(), event.missingParts(), VisitPartStatus.MISSING);
        log.warn("Visit {} is waiting for parts: {}", event.visitId(),
                event.missingParts().stream().map(PricedPartLine::partNumber).toList());
        updatePartsStatus(event.visitId(), PartsStatus.MISSING);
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
    }

    private void updatePartsStatus(Long visitId, PartsStatus partsStatus) {
        inspectionRepository.findForUpdateByVisitId(visitId)
                .filter(inspection -> inspection.getStatus() == InspectionStatus.APPROVED)
                .ifPresentOrElse(inspection -> {
                    inspection.setPartsStatus(partsStatus);
                    log.info("Parts for visit {} are {}", visitId, partsStatus);
                }, () -> log.info("Parts {} for visit {} recorded, inspection is not waiting for parts",
                        partsStatus, visitId));
    }
}

package com.autoservice.diagnostics.service;

import com.autoservice.common.event.parts.PartLine;
import com.autoservice.diagnostics.entity.Fault;
import com.autoservice.diagnostics.entity.FaultPart;
import com.autoservice.diagnostics.entity.Inspection;
import com.autoservice.diagnostics.entity.VisitPart;
import com.autoservice.diagnostics.model.InspectionStatus;
import com.autoservice.diagnostics.model.PartsStatus;
import com.autoservice.diagnostics.model.VisitPartStatus;
import com.autoservice.diagnostics.repository.VisitPartRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class PartsStatusEvaluator {

    private final VisitPartRepository visitPartRepository;

    public PartsStatus evaluate(Inspection inspection) {
        List<Fault> relevant = inspection.getStatus() == InspectionStatus.COMPLETED
                ? inspection.getFaults().stream().filter(fault -> !fault.isRejected()).toList()
                : inspection.getApprovedFaults();
        Map<String, Integer> needed = parts(relevant).stream()
                .collect(Collectors.toMap(PartLine::partNumber, PartLine::quantity));
        if (needed.isEmpty()) {
            return PartsStatus.NOT_REQUIRED;
        }
        Map<String, VisitPart> known = visitPartRepository.findByVisitIdOrderByPartNumberAsc(inspection.getVisitId())
                .stream()
                .collect(Collectors.toMap(VisitPart::getPartNumber, Function.identity()));
        if (!known.keySet().containsAll(needed.keySet())) {
            return PartsStatus.PENDING;
        }
        boolean missing = needed.keySet().stream()
                .anyMatch(partNumber -> known.get(partNumber).getStatus() == VisitPartStatus.MISSING);
        return missing ? PartsStatus.MISSING : PartsStatus.RESERVED;
    }

    public List<PartLine> parts(Collection<Fault> faults) {
        return faults.stream()
                .flatMap(fault -> fault.getParts().stream())
                .collect(Collectors.toMap(FaultPart::getPartNumber, FaultPart::getQuantity, Integer::sum,
                        LinkedHashMap::new))
                .entrySet().stream()
                .map(entry -> new PartLine(entry.getKey(), entry.getValue()))
                .toList();
    }
}

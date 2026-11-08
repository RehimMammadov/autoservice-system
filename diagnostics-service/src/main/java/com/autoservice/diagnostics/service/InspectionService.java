package com.autoservice.diagnostics.service;

import com.autoservice.diagnostics.dto.request.CreateInspectionRequest;
import com.autoservice.diagnostics.dto.request.FaultRequest;
import com.autoservice.diagnostics.dto.response.FaultResponse;
import com.autoservice.diagnostics.dto.response.InspectionResponse;
import com.autoservice.diagnostics.dto.response.InspectionSummaryResponse;
import com.autoservice.diagnostics.entity.Fault;
import com.autoservice.diagnostics.entity.Inspection;
import com.autoservice.diagnostics.entity.Mechanic;
import com.autoservice.diagnostics.exception.ConflictException;
import com.autoservice.diagnostics.exception.NotFoundException;
import com.autoservice.diagnostics.mapper.FaultMapper;
import com.autoservice.diagnostics.mapper.InspectionMapper;
import com.autoservice.diagnostics.model.InspectionStatus;
import com.autoservice.diagnostics.repository.FaultRepository;
import com.autoservice.diagnostics.repository.InspectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class InspectionService {

    private final InspectionRepository inspectionRepository;
    private final FaultRepository faultRepository;
    private final MechanicService mechanicService;
    private final InspectionMapper inspectionMapper;
    private final FaultMapper faultMapper;

    @Transactional
    public InspectionResponse create(CreateInspectionRequest request) {
        if (inspectionRepository.existsByVisitId(request.visitId())) {
            throw new ConflictException("Inspection for visit " + request.visitId() + " already exists");
        }
        Mechanic inspector = mechanicService.pickLeastLoaded(request.specialization());

        Inspection inspection = new Inspection();
        inspection.setVisitId(request.visitId());
        inspection.setPlateNumber(request.plateNumber().trim().toUpperCase(Locale.ROOT));
        inspection.setComplaint(request.complaint().trim());
        inspection.setStatus(InspectionStatus.IN_PROGRESS);
        inspection.setInspector(inspector);
        inspection = inspectionRepository.save(inspection);

        log.info("Inspection {} started for visit {} ({}), inspector {}",
                inspection.getId(), inspection.getVisitId(), inspection.getPlateNumber(), inspector.getFullName());
        return inspectionMapper.toResponse(inspection);
    }

    @Transactional(readOnly = true)
    public List<InspectionSummaryResponse> findAll(InspectionStatus status) {
        List<Inspection> inspections = status == null
                ? inspectionRepository.findAllByOrderByStartedAtDesc()
                : inspectionRepository.findByStatusOrderByStartedAtDesc(status);
        return inspectionMapper.toSummaries(inspections);
    }

    @Transactional(readOnly = true)
    public InspectionResponse findById(Long id) {
        return inspectionMapper.toResponse(get(id));
    }

    @Transactional(readOnly = true)
    public InspectionResponse findByVisit(Long visitId) {
        return inspectionMapper.toResponse(getByVisit(visitId));
    }

    @Transactional(readOnly = true)
    public List<FaultResponse> findFaultsByVisit(Long visitId) {
        return faultMapper.toResponses(getByVisit(visitId).getFaultsByPriority());
    }

    @Transactional
    public FaultResponse addFault(Long inspectionId, FaultRequest request) {
        Inspection inspection = get(inspectionId);
        requireInProgress(inspection);
        Mechanic mechanic = mechanicService.pickLeastLoaded(request.category());

        Fault fault = new Fault();
        fault.setTitle(request.title().trim());
        fault.setDescription(request.description() == null ? null : request.description().trim());
        fault.setCategory(request.category());
        fault.setPriority(request.priority());
        fault.setLaborHours(request.laborHours());
        fault.setMechanic(mechanic);
        if (request.parts() != null) {
            request.parts().stream().map(faultMapper::toPart).forEach(fault.getParts()::add);
        }
        inspection.addFault(fault);
        fault = faultRepository.save(fault);

        log.info("Fault {} \"{}\" [{}] added to inspection {}, assigned to {} ({})",
                fault.getId(), fault.getTitle(), fault.getPriority(), inspectionId,
                mechanic.getFullName(), mechanic.getSpecialization());
        return faultMapper.toResponse(fault);
    }

    @Transactional
    public void removeFault(Long inspectionId, Long faultId) {
        Inspection inspection = get(inspectionId);
        requireInProgress(inspection);
        Fault fault = inspection.getFaults().stream()
                .filter(candidate -> candidate.getId().equals(faultId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Fault " + faultId + " not found in inspection " + inspectionId));
        inspection.getFaults().remove(fault);
        log.info("Fault {} removed from inspection {}", faultId, inspectionId);
    }

    @Transactional
    public InspectionResponse complete(Long inspectionId) {
        Inspection inspection = get(inspectionId);
        requireInProgress(inspection);
        inspection.setStatus(InspectionStatus.COMPLETED);
        inspection.setCompletedAt(Instant.now());
        log.info("Inspection {} completed for visit {}: {} fault(s), {} labor hours",
                inspectionId, inspection.getVisitId(), inspection.getFaultCount(), inspection.getTotalLaborHours());
        return inspectionMapper.toResponse(inspection);
    }

    private void requireInProgress(Inspection inspection) {
        if (inspection.getStatus() != InspectionStatus.IN_PROGRESS) {
            throw new ConflictException("Inspection " + inspection.getId() + " is " + inspection.getStatus()
                    + ", faults can be changed only while it is IN_PROGRESS");
        }
    }

    private Inspection get(Long id) {
        return inspectionRepository.findWithDetailsById(id)
                .orElseThrow(() -> new NotFoundException("Inspection " + id + " not found"));
    }

    private Inspection getByVisit(Long visitId) {
        return inspectionRepository.findByVisitId(visitId)
                .orElseThrow(() -> new NotFoundException("Inspection for visit " + visitId + " not found"));
    }
}

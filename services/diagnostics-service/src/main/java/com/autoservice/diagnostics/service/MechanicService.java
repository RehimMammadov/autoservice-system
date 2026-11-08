package com.autoservice.diagnostics.service;

import com.autoservice.common.model.Specialization;
import com.autoservice.diagnostics.dto.request.MechanicActiveRequest;
import com.autoservice.diagnostics.dto.request.MechanicRequest;
import com.autoservice.diagnostics.dto.response.MechanicResponse;
import com.autoservice.diagnostics.entity.Mechanic;
import com.autoservice.diagnostics.exception.BusinessRuleException;
import com.autoservice.diagnostics.exception.ConflictException;
import com.autoservice.diagnostics.exception.NotFoundException;
import com.autoservice.diagnostics.mapper.MechanicMapper;
import com.autoservice.diagnostics.model.ApprovalStatus;
import com.autoservice.diagnostics.model.InspectionStatus;
import com.autoservice.diagnostics.repository.FaultRepository;
import com.autoservice.diagnostics.repository.InspectionRepository;
import com.autoservice.diagnostics.repository.MechanicRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class MechanicService {

    private final MechanicRepository mechanicRepository;
    private final FaultRepository faultRepository;
    private final InspectionRepository inspectionRepository;
    private final MechanicMapper mechanicMapper;

    @Transactional(readOnly = true)
    public List<MechanicResponse> findAll(Specialization specialization) {
        List<Mechanic> mechanics = specialization == null
                ? mechanicRepository.findAllByOrderBySpecializationAscFullNameAsc()
                : mechanicRepository.findBySpecializationOrderByFullNameAsc(specialization);
        Map<Long, Long> workloads = workloads();
        return mechanics.stream()
                .map(mechanic -> mechanicMapper.toResponse(mechanic, workloads.getOrDefault(mechanic.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public MechanicResponse findById(Long id) {
        Mechanic mechanic = get(id);
        return mechanicMapper.toResponse(mechanic, workloads().getOrDefault(id, 0L));
    }

    @Transactional
    public MechanicResponse create(MechanicRequest request) {
        Mechanic mechanic = mechanicMapper.toEntity(request);
        mechanic.setFullName(request.fullName().trim());
        mechanic = mechanicRepository.save(mechanic);
        log.info("Mechanic {} hired: {} (id={})", mechanic.getFullName(), mechanic.getSpecialization(), mechanic.getId());
        return mechanicMapper.toResponse(mechanic, 0L);
    }

    @Transactional
    public MechanicResponse changeActive(Long id, MechanicActiveRequest request) {
        Mechanic mechanic = get(id);
        boolean active = request.active();
        if (!active && hasOpenWork(id)) {
            throw new ConflictException("Mechanic " + mechanic.getFullName() + " still has open inspections or faults");
        }
        mechanic.setActive(active);
        log.info("Mechanic {} is now {}", mechanic.getFullName(), active ? "active" : "inactive");
        return mechanicMapper.toResponse(mechanic, workloads().getOrDefault(id, 0L));
    }

    @Transactional(readOnly = true)
    public Mechanic pickLeastLoaded(Specialization specialization) {
        List<Mechanic> candidates = specialization == null
                ? mechanicRepository.findByActiveTrueOrderByIdAsc()
                : mechanicRepository.findBySpecializationAndActiveTrueOrderByIdAsc(specialization);
        if (candidates.isEmpty()) {
            throw new BusinessRuleException(specialization == null
                    ? "No active mechanics available"
                    : "No active mechanic with specialization " + specialization);
        }
        Map<Long, Long> workloads = workloads();
        return candidates.stream()
                .min(Comparator.comparingLong((Mechanic mechanic) -> workloads.getOrDefault(mechanic.getId(), 0L))
                        .thenComparing(Mechanic::getId))
                .orElseThrow();
    }

    private boolean hasOpenWork(Long id) {
        return faultRepository.existsOpenFaultForMechanic(id, InspectionStatus.NO_ACTIVE_WORK, ApprovalStatus.REJECTED)
                || inspectionRepository.existsByInspectorIdAndStatus(id, InspectionStatus.IN_PROGRESS);
    }

    private Map<Long, Long> workloads() {
        Map<Long, Long> workloads = new HashMap<>();
        mechanicRepository.countOpenFaultsByMechanic(InspectionStatus.NO_ACTIVE_WORK, ApprovalStatus.REJECTED)
                .forEach(row -> workloads.merge((Long) row[0], (Long) row[1], Long::sum));
        mechanicRepository.countInspectionsByInspector(InspectionStatus.IN_PROGRESS)
                .forEach(row -> workloads.merge((Long) row[0], (Long) row[1], Long::sum));
        return workloads;
    }

    private Mechanic get(Long id) {
        return mechanicRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Mechanic " + id + " not found"));
    }
}

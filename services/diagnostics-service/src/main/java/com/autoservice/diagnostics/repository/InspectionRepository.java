package com.autoservice.diagnostics.repository;

import com.autoservice.diagnostics.entity.Inspection;
import com.autoservice.diagnostics.model.InspectionStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InspectionRepository extends JpaRepository<Inspection, Long> {

    @EntityGraph(attributePaths = {"inspector", "faults"})
    Optional<Inspection> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"inspector", "faults"})
    Optional<Inspection> findByVisitId(Long visitId);

    @EntityGraph(attributePaths = {"inspector"})
    List<Inspection> findAllByOrderByStartedAtDesc();

    @EntityGraph(attributePaths = {"inspector"})
    List<Inspection> findByStatusOrderByStartedAtDesc(InspectionStatus status);

    boolean existsByVisitId(Long visitId);

    boolean existsByInspectorIdAndStatus(Long inspectorId, InspectionStatus status);
}

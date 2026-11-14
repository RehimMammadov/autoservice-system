package com.autoservice.diagnostics.repository;

import com.autoservice.diagnostics.entity.Inspection;
import com.autoservice.diagnostics.model.InspectionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface InspectionRepository extends JpaRepository<Inspection, Long> {

    @EntityGraph(attributePaths = {"inspector", "faults"})
    Optional<Inspection> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"inspector", "faults"})
    Optional<Inspection> findByVisitId(Long visitId);

    List<Inspection> findByVisitIdIn(Collection<Long> visitIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Inspection i where i.visitId = :visitId")
    Optional<Inspection> findForUpdateByVisitId(@Param("visitId") Long visitId);

    @EntityGraph(attributePaths = {"inspector"})
    List<Inspection> findAllByOrderByStartedAtDesc();

    @EntityGraph(attributePaths = {"inspector"})
    List<Inspection> findByStatusOrderByStartedAtDesc(InspectionStatus status);

    boolean existsByVisitId(Long visitId);

    boolean existsByInspectorIdAndStatus(Long inspectorId, InspectionStatus status);
}

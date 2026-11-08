package com.autoservice.diagnostics.repository;

import com.autoservice.diagnostics.entity.Fault;
import com.autoservice.diagnostics.model.InspectionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FaultRepository extends JpaRepository<Fault, Long> {

    boolean existsByMechanicIdAndInspectionStatusNot(Long mechanicId, InspectionStatus status);
}

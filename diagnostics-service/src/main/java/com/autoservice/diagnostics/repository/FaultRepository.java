package com.autoservice.diagnostics.repository;

import com.autoservice.diagnostics.entity.Fault;
import com.autoservice.diagnostics.model.InspectionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;

public interface FaultRepository extends JpaRepository<Fault, Long> {

    boolean existsByMechanicIdAndInspectionStatusNotIn(Long mechanicId, Collection<InspectionStatus> statuses);
}

package com.autoservice.diagnostics.repository;

import com.autoservice.diagnostics.entity.Fault;
import com.autoservice.diagnostics.model.ApprovalStatus;
import com.autoservice.diagnostics.model.InspectionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;

public interface FaultRepository extends JpaRepository<Fault, Long> {

    @Query("""
            select count(f) > 0 from Fault f
            where f.mechanic.id = :mechanicId
              and f.inspection.status not in :noActiveWork
              and f.approval <> :rejected
            """)
    boolean existsOpenFaultForMechanic(@Param("mechanicId") Long mechanicId,
                                       @Param("noActiveWork") Collection<InspectionStatus> noActiveWork,
                                       @Param("rejected") ApprovalStatus rejected);
}

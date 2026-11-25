package com.autoservice.diagnostics.repository;

import com.autoservice.common.model.Specialization;
import com.autoservice.diagnostics.entity.Fault;
import com.autoservice.diagnostics.model.ApprovalStatus;
import com.autoservice.diagnostics.model.InspectionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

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

    @Query("""
            select f.inspection.visitId from Fault f
            where f.inspection.plateNumber = :plateNumber
              and f.inspection.id <> :inspectionId
              and f.inspection.repairCompletedAt >= :since
              and f.approval = com.autoservice.diagnostics.model.ApprovalStatus.APPROVED
              and f.category = :category
              and lower(f.title) = lower(:title)
            order by f.inspection.repairCompletedAt desc
            """)
    List<Long> findWarrantyVisits(@Param("plateNumber") String plateNumber,
                                  @Param("inspectionId") Long inspectionId,
                                  @Param("category") Specialization category,
                                  @Param("title") String title,
                                  @Param("since") Instant since);
}

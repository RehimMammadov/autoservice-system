package com.autoservice.diagnostics.repository;

import com.autoservice.common.model.Specialization;
import com.autoservice.diagnostics.entity.Mechanic;
import com.autoservice.diagnostics.model.ApprovalStatus;
import com.autoservice.diagnostics.model.InspectionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface MechanicRepository extends JpaRepository<Mechanic, Long> {

    List<Mechanic> findAllByOrderBySpecializationAscFullNameAsc();

    List<Mechanic> findBySpecializationOrderByFullNameAsc(Specialization specialization);

    List<Mechanic> findByActiveTrueOrderByIdAsc();

    List<Mechanic> findBySpecializationAndActiveTrueOrderByIdAsc(Specialization specialization);

    @Query("""
            select f.mechanic.id, count(f) from Fault f
            where f.inspection.status not in :noActiveWork
              and f.approval <> :rejected
            group by f.mechanic.id
            """)
    List<Object[]> countOpenFaultsByMechanic(@Param("noActiveWork") Collection<InspectionStatus> noActiveWork,
                                             @Param("rejected") ApprovalStatus rejected);

    @Query("""
            select i.inspector.id, count(i) from Inspection i
            where i.status = :inProgress
            group by i.inspector.id
            """)
    List<Object[]> countInspectionsByInspector(@Param("inProgress") InspectionStatus inProgress);
}

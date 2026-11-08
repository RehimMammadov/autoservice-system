package com.autoservice.diagnostics.repository;

import com.autoservice.diagnostics.entity.ReceptionVisit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReceptionVisitRepository extends JpaRepository<ReceptionVisit, Long> {
}

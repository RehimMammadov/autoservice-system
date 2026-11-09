package com.autoservice.diagnostics.repository;

import com.autoservice.diagnostics.entity.VisitPart;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VisitPartRepository extends JpaRepository<VisitPart, Long> {

    List<VisitPart> findByVisitIdOrderByPartNumberAsc(Long visitId);

    Optional<VisitPart> findByVisitIdAndPartNumber(Long visitId, String partNumber);
}

package com.autoservice.reception.repository;

import com.autoservice.common.model.VisitStatus;
import com.autoservice.reception.entity.Visit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VisitRepository extends JpaRepository<Visit, Long> {

    @EntityGraph(attributePaths = {"car", "client"})
    Optional<Visit> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"car", "client"})
    List<Visit> findAllByOrderByArrivedAtDesc();

    @EntityGraph(attributePaths = {"car", "client"})
    List<Visit> findByStatusOrderByArrivedAtDesc(VisitStatus status);

    @EntityGraph(attributePaths = {"car", "client"})
    List<Visit> findByStatusNotOrderByArrivedAtAsc(VisitStatus status);

    @EntityGraph(attributePaths = {"car", "client"})
    List<Visit> findByCarPlateNumberOrderByArrivedAtDesc(String plateNumber);

    boolean existsByCarIdAndStatusNot(Long carId, VisitStatus status);
}

package com.autoservice.reception.repository;

import com.autoservice.common.model.VisitStatus;
import com.autoservice.reception.entity.Visit;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.QueryHints;

import java.util.List;
import java.util.Optional;

public interface VisitRepository extends JpaRepository<Visit, Long> {

    @EntityGraph(attributePaths = {"car", "client", "bay"})
    Optional<Visit> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"car", "client", "bay"})
    List<Visit> findAllByOrderByArrivedAtDesc();

    @EntityGraph(attributePaths = {"car", "client", "bay"})
    List<Visit> findByStatusOrderByArrivedAtDesc(VisitStatus status);

    @EntityGraph(attributePaths = {"car", "client", "bay"})
    List<Visit> findByStatusNotOrderByArrivedAtAsc(VisitStatus status);

    @EntityGraph(attributePaths = {"car", "client", "bay"})
    List<Visit> findByCarPlateNumberOrderByArrivedAtDesc(String plateNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    Optional<Visit> findFirstByStatusOrderByArrivedAtAscIdAsc(VisitStatus status);

    boolean existsByCarIdAndStatusNot(Long carId, VisitStatus status);

    boolean existsByBayId(Long bayId);
}

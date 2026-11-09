package com.autoservice.parts.repository;

import com.autoservice.parts.entity.Reservation;
import com.autoservice.parts.model.ReservationStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    @EntityGraph(attributePaths = "lines")
    Optional<Reservation> findByVisitId(Long visitId);

    @EntityGraph(attributePaths = "lines")
    List<Reservation> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = "lines")
    List<Reservation> findByStatusOrderByCreatedAtDesc(ReservationStatus status);

    boolean existsByVisitId(Long visitId);
}

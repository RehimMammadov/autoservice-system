package com.autoservice.parts.repository;

import com.autoservice.parts.entity.Reservation;
import com.autoservice.parts.model.ReservationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    @Query("""
            select r.visitId from Reservation r join r.lines l
            where r.status = com.autoservice.parts.model.ReservationStatus.WAITING_PARTS
              and l.partNumber = :partNumber
              and l.status = com.autoservice.parts.model.LineStatus.MISSING
            group by r.visitId, r.createdAt
            order by r.createdAt
            """)
    List<Long> findVisitsWaitingForPart(@Param("partNumber") String partNumber);

    @Query("""
            select coalesce(sum(l.quantity), 0) from Reservation r join r.lines l
            where r.status = com.autoservice.parts.model.ReservationStatus.WAITING_PARTS
              and l.partNumber = :partNumber
              and l.status = com.autoservice.parts.model.LineStatus.MISSING
            """)
    long countMissingQuantity(@Param("partNumber") String partNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reservation r where r.visitId = :visitId")
    Optional<Reservation> findForUpdateByVisitId(@Param("visitId") Long visitId);
}

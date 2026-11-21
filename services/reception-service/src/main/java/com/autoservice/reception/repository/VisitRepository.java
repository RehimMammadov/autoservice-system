package com.autoservice.reception.repository;

import com.autoservice.common.model.VisitStatus;
import com.autoservice.reception.entity.Visit;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface VisitRepository extends JpaRepository<Visit, Long> {

    @EntityGraph(attributePaths = {"car", "client", "bay"})
    Optional<Visit> findWithDetailsById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Visit> findForUpdateById(Long id);

    @EntityGraph(attributePaths = {"car", "client", "bay"})
    List<Visit> findAllByOrderByArrivedAtDesc();

    @EntityGraph(attributePaths = {"car", "client", "bay"})
    List<Visit> findByStatusOrderByArrivedAtDesc(VisitStatus status);

    @EntityGraph(attributePaths = {"car", "client", "bay"})
    List<Visit> findByStatusNotInOrderByArrivedAtAsc(Collection<VisitStatus> statuses);

    @EntityGraph(attributePaths = {"car", "client", "bay"})
    List<Visit> findByCarIdOrderByArrivedAtDesc(Long carId);

    @EntityGraph(attributePaths = {"car", "client"})
    List<Visit> findByStatusOrderByArrivedAtAscIdAsc(VisitStatus status);

    @Query("select v.id from Visit v where v.status = :status order by v.arrivedAt asc, v.id asc")
    List<Long> findIdsInQueueOrder(@Param("status") VisitStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    Optional<Visit> findFirstByStatusOrderByArrivedAtAscIdAsc(VisitStatus status);

    boolean existsByCarIdAndStatusNotIn(Long carId, Collection<VisitStatus> statuses);

    Optional<Visit> findFirstByCarIdAndStatusNotOrderByArrivedAtDesc(Long carId, VisitStatus status);

    boolean existsByBayId(Long bayId);

    long countByStatusNotIn(Collection<VisitStatus> statuses);

    long countByStatus(VisitStatus status);

    long countByClientIdAndStatusNot(Long clientId, VisitStatus status);

    @EntityGraph(attributePaths = {"car", "client", "bay"})
    List<Visit> findByClientIdOrderByArrivedAtDesc(Long clientId);

    @Query("""
            select v.client.id, v.car.id, count(v), max(v.arrivedAt)
            from Visit v
            where v.status <> com.autoservice.common.model.VisitStatus.CANCELLED
            group by v.client.id, v.car.id
            """)
    List<Object[]> visitStatsByClientAndCar();

    @Query("""
            select v.car.id, v.status
            from Visit v
            where v.arrivedAt = (select max(o.arrivedAt) from Visit o where o.car = v.car)
            """)
    List<Object[]> latestVisitStatusByCar();
}

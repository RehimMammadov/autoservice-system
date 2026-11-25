package com.autoservice.reception.repository;

import com.autoservice.reception.entity.ServiceBay;
import com.autoservice.reception.model.BayStatus;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.QueryHints;

import java.util.List;
import java.util.Optional;

public interface ServiceBayRepository extends JpaRepository<ServiceBay, Long> {

    @EntityGraph(attributePaths = {"currentVisit", "currentVisit.car"})
    List<ServiceBay> findAllByOrderByIdAsc();

    @EntityGraph(attributePaths = {"currentVisit", "currentVisit.car"})
    List<ServiceBay> findByStatusOrderByIdAsc(BayStatus status);

    @EntityGraph(attributePaths = {"currentVisit", "currentVisit.car"})
    Optional<ServiceBay> findWithVisitById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    Optional<ServiceBay> findFirstByStatusOrderByIdAsc(BayStatus status);

    long countByStatus(BayStatus status);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}

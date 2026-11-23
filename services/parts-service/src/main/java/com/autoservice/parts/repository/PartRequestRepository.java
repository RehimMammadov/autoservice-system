package com.autoservice.parts.repository;

import com.autoservice.parts.entity.PartRequest;
import com.autoservice.parts.model.PartRequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PartRequestRepository extends JpaRepository<PartRequest, Long> {

    @EntityGraph(attributePaths = {"part", "supplierOrder"})
    List<PartRequest> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"part", "supplierOrder"})
    List<PartRequest> findByVisitIdOrderByCreatedAtDesc(Long visitId);

    List<PartRequest> findBySupplierOrderIdAndStatus(Long supplierOrderId, PartRequestStatus status);

    @EntityGraph(attributePaths = {"supplierOrder"})
    List<PartRequest> findByVisitIdAndStatusIn(Long visitId, Collection<PartRequestStatus> statuses);

    List<PartRequest> findByVisitIdAndPartNumberAndStatusIn(Long visitId, String partNumber,
                                                            Collection<PartRequestStatus> statuses);

    @Query("select r.status, count(r) from PartRequest r group by r.status")
    List<Object[]> countByStatus();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from PartRequest r where r.id = :id")
    Optional<PartRequest> findForUpdateById(@Param("id") Long id);
}

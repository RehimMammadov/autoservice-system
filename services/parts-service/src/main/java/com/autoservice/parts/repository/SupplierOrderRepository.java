package com.autoservice.parts.repository;

import com.autoservice.parts.entity.SupplierOrder;
import com.autoservice.parts.model.SupplierOrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SupplierOrderRepository extends JpaRepository<SupplierOrder, Long> {

    @EntityGraph(attributePaths = {"part", "supplier"})
    List<SupplierOrder> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"part", "supplier"})
    List<SupplierOrder> findByStatusOrderByCreatedAtDesc(SupplierOrderStatus status);

    @EntityGraph(attributePaths = {"part", "supplier"})
    Optional<SupplierOrder> findWithDetailsById(Long id);

    boolean existsByPartIdAndStatus(Long partId, SupplierOrderStatus status);

    @Query("select o.part.id, sum(o.quantity) from SupplierOrder o where o.status = :status group by o.part.id")
    List<Object[]> sumQuantityByPart(@Param("status") SupplierOrderStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from SupplierOrder o where o.id = :id")
    Optional<SupplierOrder> findForUpdateById(@Param("id") Long id);
}

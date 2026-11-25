package com.autoservice.parts.repository;

import com.autoservice.parts.entity.SparePart;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SparePartRepository extends JpaRepository<SparePart, Long> {

    @EntityGraph(attributePaths = "supplier")
    List<SparePart> findAllByOrderByPartNumberAsc();

    Optional<SparePart> findByPartNumber(String partNumber);

    boolean existsByPartNumber(String partNumber);

    @Query("""
            select p from SparePart p
            where p.stockQuantity - p.reservedQuantity < p.minStockLevel
            order by (p.stockQuantity - p.reservedQuantity - p.minStockLevel), p.partNumber
            """)
    List<SparePart> findLowStock();

    @Query("select p from SparePart p left join fetch p.analogs where p.id = :id")
    Optional<SparePart> findWithAnalogsById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from SparePart p where p.partNumber in :partNumbers order by p.partNumber")
    List<SparePart> findForUpdateByPartNumbers(@Param("partNumbers") Collection<String> partNumbers);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from SparePart p where p.id = :id")
    Optional<SparePart> findForUpdateById(@Param("id") Long id);
}

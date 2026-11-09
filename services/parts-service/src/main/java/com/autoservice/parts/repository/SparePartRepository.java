package com.autoservice.parts.repository;

import com.autoservice.parts.entity.SparePart;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SparePartRepository extends JpaRepository<SparePart, Long> {

    List<SparePart> findAllByOrderByPartNumberAsc();

    Optional<SparePart> findByPartNumber(String partNumber);

    boolean existsByPartNumber(String partNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from SparePart p where p.partNumber in :partNumbers order by p.partNumber")
    List<SparePart> findForUpdateByPartNumbers(@Param("partNumbers") Collection<String> partNumbers);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from SparePart p where p.id = :id")
    Optional<SparePart> findForUpdateById(@Param("id") Long id);
}

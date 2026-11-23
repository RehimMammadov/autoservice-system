package com.autoservice.billing.repository;

import com.autoservice.billing.entity.BonusAccount;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface BonusAccountRepository extends JpaRepository<BonusAccount, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from BonusAccount a where a.clientId = :clientId")
    Optional<BonusAccount> findForUpdate(@Param("clientId") Long clientId);
}

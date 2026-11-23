package com.autoservice.billing.repository;

import com.autoservice.billing.entity.BonusTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BonusTransactionRepository extends JpaRepository<BonusTransaction, Long> {

    List<BonusTransaction> findTop50ByClientIdOrderByCreatedAtDescIdDesc(Long clientId);
}

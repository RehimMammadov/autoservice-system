package com.autoservice.billing.repository;

import com.autoservice.billing.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByDocumentIdOrderByPaidAtAsc(Long documentId);
}

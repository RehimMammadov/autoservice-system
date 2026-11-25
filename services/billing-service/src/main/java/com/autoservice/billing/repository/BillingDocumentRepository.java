package com.autoservice.billing.repository;

import com.autoservice.billing.entity.BillingDocument;
import com.autoservice.billing.model.DocumentKind;
import com.autoservice.billing.model.DocumentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BillingDocumentRepository extends JpaRepository<BillingDocument, Long> {

    @EntityGraph(attributePaths = "lines")
    Optional<BillingDocument> findByVisitIdAndKind(Long visitId, DocumentKind kind);

    @EntityGraph(attributePaths = "lines")
    Optional<BillingDocument> findWithLinesById(Long id);

    List<BillingDocument> findByKindOrderByIssuedAtDesc(DocumentKind kind);

    List<BillingDocument> findByKindAndClientIdOrderByIssuedAtDesc(DocumentKind kind, Long clientId);

    @EntityGraph(attributePaths = "lines")
    List<BillingDocument> findByKindAndIssuedAtGreaterThanEqualAndIssuedAtLessThan(DocumentKind kind, Instant from,
                                                                                 Instant to);

    List<BillingDocument> findByKindAndStatusIn(DocumentKind kind, Collection<DocumentStatus> statuses);

    List<BillingDocument> findByKindAndStatusOrderByIssuedAtDesc(DocumentKind kind, DocumentStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from BillingDocument d where d.visitId = :visitId and d.kind = :kind")
    Optional<BillingDocument> findForUpdate(@Param("visitId") Long visitId, @Param("kind") DocumentKind kind);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from BillingDocument d where d.id = :id")
    Optional<BillingDocument> findForUpdateById(@Param("id") Long id);
}

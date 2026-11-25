package com.autoservice.parts.repository;

import com.autoservice.parts.entity.SupplierOffer;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SupplierOfferRepository extends JpaRepository<SupplierOffer, Long> {

    @EntityGraph(attributePaths = "supplier")
    List<SupplierOffer> findByPartIdOrderByPriceAsc(Long partId);

    @EntityGraph(attributePaths = "supplier")
    List<SupplierOffer> findByPartIdAndSupplierActiveTrue(Long partId);

    Optional<SupplierOffer> findByPartIdAndSupplierId(Long partId, Long supplierId);
}

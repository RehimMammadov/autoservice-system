package com.autoservice.parts.service;

import com.autoservice.parts.dto.request.SupplierOfferRequest;
import com.autoservice.parts.dto.request.SupplierRequest;
import com.autoservice.parts.dto.response.SupplierOfferResponse;
import com.autoservice.parts.dto.response.SupplierResponse;
import com.autoservice.parts.entity.SparePart;
import com.autoservice.parts.entity.Supplier;
import com.autoservice.parts.entity.SupplierOffer;
import com.autoservice.parts.exception.ConflictException;
import com.autoservice.parts.exception.NotFoundException;
import com.autoservice.parts.mapper.SupplierMapper;
import com.autoservice.parts.repository.SparePartRepository;
import com.autoservice.parts.repository.SupplierOfferRepository;
import com.autoservice.parts.repository.SupplierRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupplierService {

    public static final String SUPPLIERS = "suppliers";

    private final SupplierRepository supplierRepository;
    private final SupplierOfferRepository supplierOfferRepository;
    private final SparePartRepository sparePartRepository;
    private final SupplierMapper supplierMapper;

    @Cacheable(SUPPLIERS)
    @Transactional(readOnly = true)
    public List<SupplierResponse> findAll() {
        return supplierMapper.toResponses(supplierRepository.findAllByOrderByNameAsc());
    }

    @Transactional(readOnly = true)
    public SupplierResponse findById(Long id) {
        return supplierMapper.toResponse(get(id));
    }

    @CacheEvict(value = SUPPLIERS, allEntries = true)
    @Transactional
    public SupplierResponse create(SupplierRequest request) {
        if (supplierRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw new ConflictException("Supplier " + request.name().trim() + " already exists");
        }
        Supplier supplier = apply(new Supplier(), request);
        supplier = supplierRepository.save(supplier);
        log.info("Supplier {} \"{}\" added, delivery {} day(s)", supplier.getId(), supplier.getName(),
                supplier.getDeliveryDays());
        return supplierMapper.toResponse(supplier);
    }

    @CacheEvict(value = SUPPLIERS, allEntries = true)
    @Transactional
    public SupplierResponse update(Long id, SupplierRequest request) {
        Supplier supplier = get(id);
        if (!supplier.getName().equalsIgnoreCase(request.name().trim())
                && supplierRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw new ConflictException("Supplier " + request.name().trim() + " already exists");
        }
        apply(supplier, request);
        log.info("Supplier {} updated: delivery {} day(s), active {}", supplier.getName(), supplier.getDeliveryDays(),
                supplier.isActive());
        return supplierMapper.toResponse(supplier);
    }

    @Transactional(readOnly = true)
    public List<SupplierOfferResponse> findOffers(Long partId) {
        requirePart(partId);
        return supplierMapper.toOfferResponses(supplierOfferRepository.findByPartIdOrderByPriceAsc(partId));
    }

    @Transactional
    public SupplierOfferResponse saveOffer(Long partId, SupplierOfferRequest request) {
        SparePart part = requirePart(partId);
        Supplier supplier = get(request.supplierId());
        SupplierOffer offer = supplierOfferRepository.findByPartIdAndSupplierId(partId, supplier.getId())
                .orElseGet(SupplierOffer::new);
        offer.setPart(part);
        offer.setSupplier(supplier);
        offer.setPrice(request.price());
        offer.setDeliveryDays(request.deliveryDays() != null ? request.deliveryDays() : supplier.getDeliveryDays());
        offer = supplierOfferRepository.save(offer);
        log.info("Offer for {} from {}: {} in {} day(s)", part.getPartNumber(), supplier.getName(), offer.getPrice(),
                offer.getDeliveryDays());
        return supplierMapper.toOfferResponse(offer);
    }

    @Transactional
    public void deleteOffer(Long partId, Long supplierId) {
        SupplierOffer offer = supplierOfferRepository.findByPartIdAndSupplierId(partId, supplierId)
                .orElseThrow(() -> new NotFoundException("Supplier " + supplierId + " has no offer for part " + partId));
        supplierOfferRepository.delete(offer);
    }

    private Supplier apply(Supplier supplier, SupplierRequest request) {
        supplier.setName(request.name().trim());
        supplier.setPhone(request.phone());
        supplier.setEmail(request.email());
        supplier.setDeliveryDays(request.deliveryDays());
        supplier.setActive(request.active() == null || request.active());
        return supplier;
    }

    private SparePart requirePart(Long partId) {
        return sparePartRepository.findById(partId)
                .orElseThrow(() -> new NotFoundException("Part " + partId + " not found"));
    }

    private Supplier get(Long id) {
        return supplierRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Supplier " + id + " not found"));
    }
}

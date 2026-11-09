package com.autoservice.parts.service;

import com.autoservice.parts.dto.request.SupplierOrderCreateRequest;
import com.autoservice.parts.dto.response.SupplierOrderResponse;
import com.autoservice.parts.entity.SparePart;
import com.autoservice.parts.entity.SupplierOffer;
import com.autoservice.parts.entity.SupplierOrder;
import com.autoservice.parts.exception.BusinessRuleException;
import com.autoservice.parts.exception.ConflictException;
import com.autoservice.parts.exception.NotFoundException;
import com.autoservice.parts.mapper.SupplierMapper;
import com.autoservice.parts.messaging.SupplierOrderRequest;
import com.autoservice.parts.model.OrderReason;
import com.autoservice.parts.model.SupplierOrderStatus;
import com.autoservice.parts.repository.SparePartRepository;
import com.autoservice.parts.repository.SupplierOfferRepository;
import com.autoservice.parts.repository.SupplierOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupplierOrderService {

    private static final Comparator<SupplierOffer> CHEAPEST =
            Comparator.comparing(SupplierOffer::getPrice).thenComparing(SupplierOffer::getDeliveryDays);
    private static final Comparator<SupplierOffer> FASTEST =
            Comparator.comparing(SupplierOffer::getDeliveryDays).thenComparing(SupplierOffer::getPrice);

    private final SupplierOrderRepository supplierOrderRepository;
    private final SupplierOfferRepository supplierOfferRepository;
    private final SparePartRepository sparePartRepository;
    private final ReservationService reservationService;
    private final StockMonitor stockMonitor;
    private final SupplierMapper supplierMapper;

    @Transactional
    public void placeAutomatic(SupplierOrderRequest request) {
        Optional<SparePart> found = sparePartRepository.findForUpdateByPartNumbers(List.of(request.partNumber()))
                .stream().findFirst();
        if (found.isEmpty()) {
            log.warn("Supplier order request {} skipped: part {} is not in the catalog", request.requestId(),
                    request.partNumber());
            return;
        }
        SparePart part = found.get();
        if (supplierOrderRepository.existsByPartIdAndStatus(part.getId(), SupplierOrderStatus.ORDERED)) {
            log.info("Supplier order for {} is already open, request {} skipped", part.getPartNumber(),
                    request.requestId());
            return;
        }
        List<SupplierOffer> offers = supplierOfferRepository.findByPartIdAndSupplierActiveTrue(part.getId());
        if (offers.isEmpty()) {
            log.warn("No active supplier sells {}, automatic order is not possible", part.getPartNumber());
            return;
        }
        Comparator<SupplierOffer> policy = request.reason() == OrderReason.CUSTOMER_WAITING ? FASTEST : CHEAPEST;
        SupplierOffer offer = offers.stream().min(policy).orElseThrow();
        int quantity = Math.max(part.getReorderQuantity(), request.shortage());
        SupplierOrder order = create(part, offer, quantity, request.reason());
        log.info("Supplier order {} placed automatically: {} x{} from {} at {} ({} policy, expected {})",
                order.getId(), part.getPartNumber(), quantity, offer.getSupplier().getName(), offer.getPrice(),
                policy == FASTEST ? "fastest" : "cheapest", order.getExpectedAt());
    }

    @Transactional
    public SupplierOrderResponse placeManual(SupplierOrderCreateRequest request) {
        SparePart part = sparePartRepository.findForUpdateById(request.partId())
                .orElseThrow(() -> new NotFoundException("Part " + request.partId() + " not found"));
        if (supplierOrderRepository.existsByPartIdAndStatus(part.getId(), SupplierOrderStatus.ORDERED)) {
            throw new ConflictException("Part " + part.getPartNumber() + " already has an open supplier order");
        }
        List<SupplierOffer> offers = supplierOfferRepository.findByPartIdAndSupplierActiveTrue(part.getId());
        SupplierOffer offer = request.supplierId() == null
                ? offers.stream().min(CHEAPEST)
                .orElseThrow(() -> new BusinessRuleException("No active supplier sells " + part.getPartNumber()))
                : offers.stream().filter(candidate -> candidate.getSupplier().getId().equals(request.supplierId()))
                .findFirst()
                .orElseThrow(() -> new BusinessRuleException("Supplier " + request.supplierId()
                        + " does not sell " + part.getPartNumber() + " or is inactive"));
        SupplierOrder order = create(part, offer, request.quantity(), OrderReason.MANUAL);
        log.info("Supplier order {} placed manually: {} x{} from {}", order.getId(), part.getPartNumber(),
                request.quantity(), offer.getSupplier().getName());
        return supplierMapper.toResponse(order);
    }

    @Transactional
    public SupplierOrderResponse deliver(Long id) {
        SupplierOrder order = getForUpdate(id);
        requireOrdered(order, "delivered");
        SparePart part = sparePartRepository.findForUpdateById(order.getPart().getId()).orElseThrow();
        part.receive(order.getQuantity());
        order.setStatus(SupplierOrderStatus.DELIVERED);
        order.setDeliveredAt(Instant.now());
        log.info("Supplier order {} delivered: {} x{} from {}, stock now {}", order.getId(), part.getPartNumber(),
                order.getQuantity(), order.getSupplier().getName(), part.getStockQuantity());
        reservationService.fulfillWaiting(part);
        supplierOrderRepository.flush();
        stockMonitor.check(part);
        return supplierMapper.toResponse(order);
    }

    @Transactional
    public SupplierOrderResponse cancel(Long id) {
        SupplierOrder order = getForUpdate(id);
        requireOrdered(order, "cancelled");
        order.setStatus(SupplierOrderStatus.CANCELLED);
        log.info("Supplier order {} for {} cancelled", order.getId(), order.getPart().getPartNumber());
        return supplierMapper.toResponse(order);
    }

    @Transactional(readOnly = true)
    public List<SupplierOrderResponse> findAll(SupplierOrderStatus status) {
        return supplierMapper.toOrderResponses(status == null
                ? supplierOrderRepository.findAllByOrderByCreatedAtDesc()
                : supplierOrderRepository.findByStatusOrderByCreatedAtDesc(status));
    }

    @Transactional(readOnly = true)
    public SupplierOrderResponse findById(Long id) {
        return supplierOrderRepository.findWithDetailsById(id)
                .map(supplierMapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Supplier order " + id + " not found"));
    }

    private SupplierOrder create(SparePart part, SupplierOffer offer, int quantity, OrderReason reason) {
        SupplierOrder order = new SupplierOrder();
        order.setPart(part);
        order.setSupplier(offer.getSupplier());
        order.setQuantity(quantity);
        order.setUnitPrice(offer.getPrice());
        order.setReason(reason);
        order.setExpectedAt(Instant.now().plus(Duration.ofDays(offer.getDeliveryDays())));
        return supplierOrderRepository.save(order);
    }

    private void requireOrdered(SupplierOrder order, String action) {
        if (order.getStatus() != SupplierOrderStatus.ORDERED) {
            throw new ConflictException("Supplier order " + order.getId() + " is "
                    + order.getStatus().name().toLowerCase(Locale.ROOT) + " and cannot be " + action);
        }
    }

    private SupplierOrder getForUpdate(Long id) {
        return supplierOrderRepository.findForUpdateById(id)
                .orElseThrow(() -> new NotFoundException("Supplier order " + id + " not found"));
    }
}

package com.autoservice.parts.service;

import com.autoservice.common.event.parts.PartRequestChangedEvent;
import com.autoservice.common.event.parts.PartsArrivedEvent;
import com.autoservice.common.event.parts.PartsReservedEvent;
import com.autoservice.common.event.parts.PartsUnavailableEvent;
import com.autoservice.common.event.parts.PricedPartLine;
import com.autoservice.common.event.parts.SupplierOrderDeliveredEvent;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.parts.dto.request.PartRequestCreateRequest;
import com.autoservice.parts.dto.response.PartRequestResponse;
import com.autoservice.parts.entity.PartRequest;
import com.autoservice.parts.entity.SparePart;
import com.autoservice.parts.entity.SupplierOrder;
import com.autoservice.parts.exception.BusinessRuleException;
import com.autoservice.parts.exception.ConflictException;
import com.autoservice.parts.exception.NotFoundException;
import com.autoservice.parts.messaging.SupplierOrderCancelled;
import com.autoservice.parts.model.PartRequestStatus;
import com.autoservice.parts.model.SupplierOrderStatus;
import com.autoservice.parts.repository.PartRequestRepository;
import com.autoservice.parts.repository.SparePartRepository;
import com.autoservice.parts.repository.SupplierOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class PartRequestService {

    private static final Set<PartRequestStatus> OPEN = Set.of(PartRequestStatus.NEW, PartRequestStatus.ORDERED,
            PartRequestStatus.RECEIVED);

    private final PartRequestRepository requestRepository;
    private final SparePartRepository sparePartRepository;
    private final SupplierOrderRepository supplierOrderRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public List<PartRequestResponse> findAll(PartRequestStatus status, Long visitId) {
        List<PartRequest> requests = visitId != null
                ? requestRepository.findByVisitIdOrderByCreatedAtDesc(visitId)
                : requestRepository.findAllByOrderByCreatedAtDesc();
        return requests.stream()
                .filter(request -> status == null || request.getStatus() == status)
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PartRequestResponse findById(Long id) {
        return toResponse(get(id));
    }

    @Transactional(readOnly = true)
    public Map<PartRequestStatus, Long> counts() {
        Map<PartRequestStatus, Long> counts = new EnumMap<>(PartRequestStatus.class);
        for (PartRequestStatus status : PartRequestStatus.values()) {
            counts.put(status, 0L);
        }
        for (Object[] row : requestRepository.countByStatus()) {
            counts.put((PartRequestStatus) row[0], (Long) row[1]);
        }
        return counts;
    }

    @Transactional
    public PartRequestResponse create(PartRequestCreateRequest request, String username) {
        PartRequest partRequest = new PartRequest();
        if (request.partId() != null) {
            SparePart part = sparePartRepository.findById(request.partId())
                    .orElseThrow(() -> new NotFoundException("Spare part " + request.partId() + " not found"));
            partRequest.setPart(part);
            partRequest.setPartNumber(part.getPartNumber());
            partRequest.setPartName(part.getName());
        } else {
            if (request.partName() == null || request.partName().isBlank()) {
                throw new BusinessRuleException("Choose a part from the catalog or write the name of the part");
            }
            partRequest.setPartName(request.partName().trim());
        }
        partRequest.setVisitId(request.visitId());
        partRequest.setPlateNumber(blankToNull(request.plateNumber(), true));
        partRequest.setQuantity(request.quantity());
        partRequest.setComment(blankToNull(request.comment(), false));
        partRequest.setRequestedBy(username);
        PartRequest saved = requestRepository.save(partRequest);
        log.info("Part request {} from {}: {} x{} for visit {}", saved.getId(), username, saved.getPartName(),
                saved.getQuantity(), saved.getVisitId());
        publish(saved, null);
        return toResponse(saved);
    }

    @Transactional
    public PartRequestResponse order(Long id, Long supplierOrderId, String username) {
        PartRequest request = getForUpdate(id);
        requireStatus(request, "ordered", PartRequestStatus.NEW);
        SupplierOrder order = supplierOrderRepository.findById(supplierOrderId)
                .orElseThrow(() -> new NotFoundException("Supplier order " + supplierOrderId + " not found"));
        if (order.getStatus() != SupplierOrderStatus.ORDERED) {
            throw new ConflictException("Supplier order " + order.getId() + " is "
                    + order.getStatus().name().toLowerCase(Locale.ROOT) + ", an open order is needed");
        }
        if (request.getPart() != null && !request.getPart().getId().equals(order.getPart().getId())) {
            throw new BusinessRuleException("Supplier order " + order.getId() + " is for "
                    + order.getPart().getPartNumber() + ", the request is for " + request.getPartNumber());
        }
        if (request.getPart() == null) {
            request.setPart(order.getPart());
            request.setPartNumber(order.getPart().getPartNumber());
        }
        request.setSupplierOrder(order);
        request.setStatus(PartRequestStatus.ORDERED);
        request.setOrderedAt(Instant.now());
        request.setHandledBy(username);
        log.info("Part request {} ordered with supplier order {} by {}", id, order.getId(), username);
        publish(request, null);
        return toResponse(request);
    }

    @Transactional
    public PartRequestResponse receive(Long id, String username) {
        PartRequest request = getForUpdate(id);
        requireStatus(request, "received", PartRequestStatus.ORDERED);
        markReceived(request);
        request.setHandledBy(username);
        return toResponse(request);
    }

    @Transactional
    public PartRequestResponse issue(Long id, String username) {
        PartRequest request = getForUpdate(id);
        requireStatus(request, "issued", PartRequestStatus.NEW, PartRequestStatus.RECEIVED);
        if (request.getPart() == null) {
            throw new BusinessRuleException("Part " + request.getPartName()
                    + " is not in the catalog yet, order it from a supplier first");
        }
        SparePart part = request.getPart();
        if (part.getAvailableQuantity() < request.getQuantity()) {
            throw new ConflictException("Only " + part.getAvailableQuantity() + " of " + part.getPartNumber()
                    + " available, " + request.getQuantity() + " requested");
        }
        request.setStatus(PartRequestStatus.ISSUED);
        request.setClosedAt(Instant.now());
        request.setHandledBy(username);
        log.info("Part request {} issued by {}: {} x{} for visit {}", id, username, part.getPartNumber(),
                request.getQuantity(), request.getVisitId());
        publish(request, null);
        return toResponse(request);
    }

    @Transactional
    public PartRequestResponse reject(Long id, String reason, String username) {
        PartRequest request = getForUpdate(id);
        requireStatus(request, "rejected", PartRequestStatus.NEW, PartRequestStatus.ORDERED,
                PartRequestStatus.RECEIVED);
        request.setStatus(PartRequestStatus.REJECTED);
        request.setRejectReason(reason.trim());
        request.setClosedAt(Instant.now());
        request.setHandledBy(username);
        log.info("Part request {} rejected by {}: {}", id, username, request.getRejectReason());
        publish(request, request.getRejectReason());
        return toResponse(request);
    }

    @EventListener
    public void onDelivered(SupplierOrderDeliveredEvent event) {
        for (PartRequest request : requestRepository.findBySupplierOrderIdAndStatus(event.orderId(),
                PartRequestStatus.ORDERED)) {
            markReceived(request);
        }
    }

    @EventListener
    public void onCancelled(SupplierOrderCancelled event) {
        for (PartRequest request : requestRepository.findBySupplierOrderIdAndStatus(event.orderId(),
                PartRequestStatus.ORDERED)) {
            request.setStatus(PartRequestStatus.NEW);
            request.setSupplierOrder(null);
            request.setOrderedAt(null);
            log.info("Supplier order {} cancelled, part request {} is new again", event.orderId(), request.getId());
            publish(request, "Supplier order #" + event.orderId() + " was cancelled");
        }
    }

    @EventListener
    public void onReserved(PartsReservedEvent event) {
        markUsed(event.visitId(), event.parts());
    }

    @EventListener
    public void onPartlyReserved(PartsUnavailableEvent event) {
        markUsed(event.visitId(), event.reservedParts());
    }

    @EventListener
    public void onArrived(PartsArrivedEvent event) {
        markUsed(event.visitId(), event.parts());
    }

    private void markUsed(Long visitId, List<PricedPartLine> reserved) {
        for (PricedPartLine line : reserved) {
            for (PartRequest request : requestRepository.findByVisitIdAndPartNumberAndStatusIn(visitId,
                    line.partNumber(), OPEN)) {
                request.setStatus(PartRequestStatus.USED);
                request.setClosedAt(Instant.now());
                log.info("Part request {} closed: {} reserved for the repair of visit {}", request.getId(),
                        line.partNumber(), visitId);
                publish(request, null);
            }
        }
    }

    private void markReceived(PartRequest request) {
        request.setStatus(PartRequestStatus.RECEIVED);
        request.setReceivedAt(Instant.now());
        log.info("Part request {} received: {} x{} for visit {}", request.getId(), request.getPartNumber(),
                request.getQuantity(), request.getVisitId());
        publish(request, null);
    }

    private void publish(PartRequest request, String reason) {
        eventPublisher.publishEvent(PartRequestChangedEvent.of(MDC.get(MessageHeaders.MDC_CORRELATION_ID),
                request.getVisitId(), request.getId(), request.getStatus().name(), request.getPartName(),
                request.getQuantity(), request.getPlateNumber(), request.getRequestedBy(), reason));
    }

    private void requireStatus(PartRequest request, String action, PartRequestStatus... allowed) {
        if (!Set.of(allowed).contains(request.getStatus())) {
            throw new ConflictException("Part request " + request.getId() + " is "
                    + request.getStatus().name().toLowerCase(Locale.ROOT) + " and cannot be " + action);
        }
    }

    private PartRequest get(Long id) {
        return requestRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Part request " + id + " not found"));
    }

    private PartRequest getForUpdate(Long id) {
        return requestRepository.findForUpdateById(id)
                .orElseThrow(() -> new NotFoundException("Part request " + id + " not found"));
    }

    private PartRequestResponse toResponse(PartRequest request) {
        SparePart part = request.getPart();
        SupplierOrder order = request.getSupplierOrder();
        return new PartRequestResponse(request.getId(), request.getVisitId(), request.getPlateNumber(),
                part == null ? null : part.getId(), request.getPartNumber(), request.getPartName(), part != null,
                part == null ? null : part.getAvailableQuantity(), request.getQuantity(), request.getComment(),
                request.getRequestedBy(), request.getStatus(), order == null ? null : order.getId(),
                order == null ? null : order.getStatus(), order == null ? null : order.getExpectedAt(),
                request.getRejectReason(), request.getHandledBy(), request.getCreatedAt(), request.getOrderedAt(),
                request.getReceivedAt(), request.getClosedAt());
    }

    private String blankToNull(String value, boolean upper) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return upper ? value.trim().toUpperCase(Locale.ROOT) : value.trim();
    }
}

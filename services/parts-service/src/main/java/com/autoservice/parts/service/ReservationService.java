package com.autoservice.parts.service;

import com.autoservice.common.command.ConsumePartsCommand;
import com.autoservice.common.command.ReleasePartsCommand;
import com.autoservice.common.command.ReservePartsCommand;
import com.autoservice.common.event.parts.PartLine;
import com.autoservice.common.event.parts.PartsArrivedEvent;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.common.event.parts.PartsConsumedEvent;
import com.autoservice.common.event.parts.PartsReleasedEvent;
import com.autoservice.common.event.parts.PartsReservedEvent;
import com.autoservice.common.event.parts.PartsUnavailableEvent;
import com.autoservice.common.event.parts.PricedPartLine;
import com.autoservice.parts.dto.response.ReservationResponse;
import com.autoservice.parts.entity.ProcessedCommand;
import com.autoservice.parts.entity.Reservation;
import com.autoservice.parts.entity.ReservationLine;
import com.autoservice.parts.entity.SparePart;
import com.autoservice.parts.exception.NotFoundException;
import com.autoservice.parts.mapper.ReservationMapper;
import com.autoservice.parts.model.LineStatus;
import com.autoservice.parts.model.ReservationStatus;
import com.autoservice.parts.repository.ProcessedCommandRepository;
import com.autoservice.parts.repository.ReservationRepository;
import com.autoservice.parts.repository.SparePartRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationService {

    private static final String UNKNOWN_PART = "Unknown part";

    private final ReservationRepository reservationRepository;
    private final SparePartRepository sparePartRepository;
    private final ProcessedCommandRepository processedCommandRepository;
    private final ReservationMapper reservationMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final StockMonitor stockMonitor;

    @Transactional
    public void reserve(ReservePartsCommand command) {
        if (alreadyProcessed(command.commandId(), "ReservePartsCommand", command.visitId())) {
            return;
        }
        if (reservationRepository.existsByVisitId(command.visitId())) {
            log.info("Reservation for visit {} already exists, command {} skipped", command.visitId(),
                    command.commandId());
            return;
        }
        Map<String, Integer> requested = merge(command.parts());
        Map<String, SparePart> stock = lockParts(requested.keySet());

        Reservation reservation = new Reservation();
        reservation.setVisitId(command.visitId());
        reservation.setInspectionId(command.inspectionId());
        requested.forEach((partNumber, quantity) -> reservation.getLines()
                .add(reserveLine(partNumber, quantity, stock.get(partNumber))));
        reservation.refreshStatus();
        Reservation saved = reservationRepository.save(reservation);
        reservationRepository.flush();
        stockMonitor.check(stock.values());

        List<PricedPartLine> reserved = priced(saved.getReservedLines());
        List<PricedPartLine> missing = priced(saved.getMissingLines());
        log.info("Reservation {} for visit {}: {} line(s) reserved, {} missing -> {}", saved.getId(),
                saved.getVisitId(), reserved.size(), missing.size(), saved.getStatus());

        eventPublisher.publishEvent(missing.isEmpty()
                ? PartsReservedEvent.of(command.correlationId(), saved.getVisitId(), saved.getId(), reserved)
                : PartsUnavailableEvent.of(command.correlationId(), saved.getVisitId(), saved.getId(), reserved,
                missing));
    }

    @Transactional
    public void release(ReleasePartsCommand command) {
        if (alreadyProcessed(command.commandId(), "ReleasePartsCommand", command.visitId())) {
            return;
        }
        Optional<Reservation> found = reservationRepository.findForUpdateByVisitId(command.visitId());
        if (found.isEmpty() || found.get().getStatus().isClosed()) {
            log.warn("Nothing to release for visit {}: reservation is {}", command.visitId(),
                    found.map(reservation -> reservation.getStatus().name()).orElse("absent"));
            return;
        }
        Reservation reservation = found.get();
        Map<String, Integer> requested = command.releaseAll()
                ? reservation.getLines().stream().collect(Collectors.toMap(ReservationLine::getPartNumber,
                ReservationLine::getQuantity, Integer::sum, LinkedHashMap::new))
                : merge(command.parts());
        Map<String, SparePart> stock = lockParts(requested.keySet());

        List<PricedPartLine> released = new ArrayList<>();
        requested.forEach((partNumber, quantity) -> reservation.findLine(partNumber).ifPresentOrElse(line -> {
            int amount = Math.min(quantity, line.getQuantity());
            if (line.isReserved() && stock.containsKey(partNumber)) {
                stock.get(partNumber).release(amount);
            }
            released.add(new PricedPartLine(partNumber, line.getPartName(), amount, line.getUnitPrice()));
            line.setQuantity(line.getQuantity() - amount);
            if (line.getQuantity() == 0) {
                reservation.getLines().remove(line);
            }
        }, () -> log.warn("Part {} is not reserved for visit {}, nothing to release", partNumber,
                command.visitId())));
        reservation.refreshStatus();

        log.info("Released {} line(s) of reservation {} for visit {} ({}) -> {}", released.size(),
                reservation.getId(), reservation.getVisitId(), command.reason(), reservation.getStatus());
        if (!released.isEmpty()) {
            eventPublisher.publishEvent(PartsReleasedEvent.of(command.correlationId(), reservation.getVisitId(),
                    reservation.getId(), command.reason(), released));
        }
    }

    @Transactional
    public void consume(ConsumePartsCommand command) {
        if (alreadyProcessed(command.commandId(), "ConsumePartsCommand", command.visitId())) {
            return;
        }
        Optional<Reservation> found = reservationRepository.findForUpdateByVisitId(command.visitId());
        if (found.isEmpty() || found.get().getStatus().isClosed()) {
            log.warn("Nothing to consume for visit {}: reservation is {}", command.visitId(),
                    found.map(reservation -> reservation.getStatus().name()).orElse("absent"));
            return;
        }
        Reservation reservation = found.get();
        List<ReservationLine> reservedLines = reservation.getReservedLines();
        Map<String, SparePart> stock = lockParts(reservedLines.stream().map(ReservationLine::getPartNumber).toList());
        reservedLines.forEach(line -> Optional.ofNullable(stock.get(line.getPartNumber()))
                .ifPresent(part -> part.consume(line.getQuantity())));
        reservation.getLines().removeIf(line -> !line.isReserved());
        reservation.setStatus(ReservationStatus.CONSUMED);
        reservationRepository.flush();
        stockMonitor.check(stock.values());

        List<PricedPartLine> consumed = priced(reservedLines);
        log.info("Reservation {} for visit {} consumed: {} line(s) written off from stock", reservation.getId(),
                reservation.getVisitId(), consumed.size());
        eventPublisher.publishEvent(PartsConsumedEvent.of(command.correlationId(), reservation.getVisitId(),
                reservation.getId(), consumed));
    }

    @Transactional
    public void fulfillWaiting(SparePart part) {
        for (Long visitId : reservationRepository.findVisitsWaitingForPart(part.getPartNumber())) {
            Reservation reservation = reservationRepository.findForUpdateByVisitId(visitId).orElseThrow();
            Optional<ReservationLine> missing = reservation.findLine(part.getPartNumber())
                    .filter(line -> !line.isReserved());
            if (missing.isEmpty()) {
                continue;
            }
            ReservationLine line = missing.get();
            if (!part.canReserve(line.getQuantity())) {
                log.info("Arrived {} x{} is not enough for visit {} (needs {}), waiting for the next delivery",
                        part.getPartNumber(), part.getAvailableQuantity(), visitId, line.getQuantity());
                return;
            }
            part.reserve(line.getQuantity());
            line.setStatus(LineStatus.RESERVED);
            line.setPartName(part.getName());
            line.setUnitPrice(part.getPrice());
            reservation.refreshStatus();
            boolean complete = reservation.getStatus() == ReservationStatus.RESERVED;
            log.info("Arrived {} x{} reserved for waiting visit {}: reservation {} is now {}", part.getPartNumber(),
                    line.getQuantity(), visitId, reservation.getId(), reservation.getStatus());
            eventPublisher.publishEvent(PartsArrivedEvent.of(MDC.get(MessageHeaders.MDC_CORRELATION_ID), visitId,
                    reservation.getId(), List.of(line.toPricedLine()), complete));
        }
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> findAll(ReservationStatus status) {
        return reservationMapper.toResponses(status == null
                ? reservationRepository.findAllByOrderByCreatedAtDesc()
                : reservationRepository.findByStatusOrderByCreatedAtDesc(status));
    }

    @Transactional(readOnly = true)
    public ReservationResponse findByVisit(Long visitId) {
        return reservationRepository.findByVisitId(visitId)
                .map(reservationMapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Reservation for visit " + visitId + " not found"));
    }

    private boolean alreadyProcessed(UUID commandId, String commandType, Long visitId) {
        if (processedCommandRepository.existsById(commandId)) {
            log.info("Duplicate {} {} for visit {} skipped", commandType, commandId, visitId);
            return true;
        }
        processedCommandRepository.save(new ProcessedCommand(commandId, commandType, visitId));
        return false;
    }

    private Map<String, SparePart> lockParts(Collection<String> partNumbers) {
        if (partNumbers.isEmpty()) {
            return Map.of();
        }
        return sparePartRepository.findForUpdateByPartNumbers(partNumbers).stream()
                .collect(Collectors.toMap(SparePart::getPartNumber, Function.identity()));
    }

    private ReservationLine reserveLine(String partNumber, int quantity, SparePart part) {
        if (part == null) {
            log.warn("Part {} is not in the catalog, marked as missing", partNumber);
            return new ReservationLine(partNumber, UNKNOWN_PART, quantity, null, LineStatus.MISSING);
        }
        if (!part.canReserve(quantity)) {
            log.warn("Part {} short: requested {}, available {}", partNumber, quantity, part.getAvailableQuantity());
            return new ReservationLine(partNumber, part.getName(), quantity, part.getPrice(), LineStatus.MISSING);
        }
        part.reserve(quantity);
        return new ReservationLine(partNumber, part.getName(), quantity, part.getPrice(), LineStatus.RESERVED);
    }

    private List<PricedPartLine> priced(List<ReservationLine> lines) {
        return lines.stream().map(ReservationLine::toPricedLine).toList();
    }

    private Map<String, Integer> merge(List<PartLine> parts) {
        return parts.stream().collect(Collectors.toMap(
                line -> line.partNumber().trim().toUpperCase(Locale.ROOT),
                PartLine::quantity,
                Integer::sum,
                LinkedHashMap::new));
    }
}

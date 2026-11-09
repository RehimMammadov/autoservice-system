package com.autoservice.parts.service;

import com.autoservice.common.command.ReservePartsCommand;
import com.autoservice.common.event.parts.PartLine;
import com.autoservice.common.event.parts.PartsReservedEvent;
import com.autoservice.common.event.parts.PartsUnavailableEvent;
import com.autoservice.common.event.parts.PricedPartLine;
import com.autoservice.parts.dto.response.ReservationResponse;
import com.autoservice.parts.entity.Reservation;
import com.autoservice.parts.entity.ReservationLine;
import com.autoservice.parts.entity.SparePart;
import com.autoservice.parts.exception.NotFoundException;
import com.autoservice.parts.mapper.ReservationMapper;
import com.autoservice.parts.model.LineStatus;
import com.autoservice.parts.model.ReservationStatus;
import com.autoservice.parts.repository.ReservationRepository;
import com.autoservice.parts.repository.SparePartRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationService {

    private static final String UNKNOWN_PART = "Unknown part";

    private final ReservationRepository reservationRepository;
    private final SparePartRepository sparePartRepository;
    private final ReservationMapper reservationMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void reserve(ReservePartsCommand command) {
        if (reservationRepository.existsByVisitId(command.visitId())) {
            log.info("Reservation for visit {} already exists, command {} skipped", command.visitId(),
                    command.commandId());
            return;
        }
        Map<String, Integer> requested = merge(command.parts());
        Map<String, SparePart> stock = sparePartRepository.findForUpdateByPartNumbers(requested.keySet()).stream()
                .collect(Collectors.toMap(SparePart::getPartNumber, Function.identity()));

        Reservation reservation = new Reservation();
        reservation.setVisitId(command.visitId());
        reservation.setInspectionId(command.inspectionId());
        requested.forEach((partNumber, quantity) -> reservation.getLines()
                .add(reserveLine(partNumber, quantity, stock.get(partNumber))));
        reservation.setStatus(reservation.getMissingLines().isEmpty()
                ? ReservationStatus.RESERVED
                : ReservationStatus.WAITING_PARTS);
        Reservation saved = reservationRepository.save(reservation);

        List<PricedPartLine> reserved = saved.getReservedLines().stream().map(ReservationLine::toPricedLine).toList();
        List<PricedPartLine> missing = saved.getMissingLines().stream().map(ReservationLine::toPricedLine).toList();
        log.info("Reservation {} for visit {}: {} line(s) reserved, {} missing -> {}", saved.getId(),
                saved.getVisitId(), reserved.size(), missing.size(), saved.getStatus());

        eventPublisher.publishEvent(missing.isEmpty()
                ? PartsReservedEvent.of(command.correlationId(), saved.getVisitId(), saved.getId(), reserved)
                : PartsUnavailableEvent.of(command.correlationId(), saved.getVisitId(), saved.getId(), reserved,
                missing));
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

    private Map<String, Integer> merge(List<PartLine> parts) {
        return parts.stream().collect(Collectors.toMap(
                line -> line.partNumber().trim().toUpperCase(Locale.ROOT),
                PartLine::quantity,
                Integer::sum,
                LinkedHashMap::new));
    }
}

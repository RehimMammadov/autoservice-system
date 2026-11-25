package com.autoservice.parts.mapper;

import com.autoservice.parts.dto.response.ReservationLineResponse;
import com.autoservice.parts.dto.response.ReservationResponse;
import com.autoservice.parts.entity.Reservation;
import com.autoservice.parts.entity.ReservationLine;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class ReservationMapper {

    public ReservationResponse toResponse(Reservation reservation) {
        List<ReservationLineResponse> lines = reservation.getLines().stream().map(this::toLine).toList();
        BigDecimal reservedTotal = reservation.getReservedLines().stream()
                .map(this::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new ReservationResponse(reservation.getId(), reservation.getVisitId(), reservation.getInspectionId(),
                reservation.getStatus(), reservedTotal, reservation.getCreatedAt(), reservation.getUpdatedAt(), lines);
    }

    public List<ReservationResponse> toResponses(List<Reservation> reservations) {
        return reservations.stream().map(this::toResponse).toList();
    }

    private ReservationLineResponse toLine(ReservationLine line) {
        return new ReservationLineResponse(line.getPartNumber(), line.getPartName(), line.getQuantity(),
                line.getUnitPrice(), line.getUnitPrice() == null ? null : amount(line), line.getStatus());
    }

    private BigDecimal amount(ReservationLine line) {
        return line.getUnitPrice() == null
                ? BigDecimal.ZERO
                : line.getUnitPrice().multiply(BigDecimal.valueOf(line.getQuantity()));
    }
}

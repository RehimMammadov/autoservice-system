package com.autoservice.reception.service;

import com.autoservice.common.model.VisitStatus;
import com.autoservice.reception.dto.response.QueueEntryResponse;
import com.autoservice.reception.dto.response.QueueResponse;
import com.autoservice.reception.entity.Visit;
import com.autoservice.reception.model.BayStatus;
import com.autoservice.reception.repository.ServiceBayRepository;
import com.autoservice.reception.repository.VisitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class QueueService {

    private final VisitRepository visitRepository;
    private final ServiceBayRepository bayRepository;

    @Transactional(readOnly = true)
    public QueueResponse getQueue() {
        List<Visit> waiting = visitRepository.findByStatusOrderByArrivedAtAscIdAsc(VisitStatus.WAITING_BAY);
        Instant now = Instant.now();
        List<QueueEntryResponse> entries = IntStream.range(0, waiting.size())
                .mapToObj(index -> toEntry(index + 1, waiting.get(index), now))
                .toList();
        return new QueueResponse(entries.size(), bayRepository.countByStatus(BayStatus.FREE), entries);
    }

    @Transactional(readOnly = true)
    public Map<Long, Integer> positions() {
        List<Long> ids = visitRepository.findIdsInQueueOrder(VisitStatus.WAITING_BAY);
        Map<Long, Integer> positions = new HashMap<>();
        for (int index = 0; index < ids.size(); index++) {
            positions.put(ids.get(index), index + 1);
        }
        return positions;
    }

    private QueueEntryResponse toEntry(int position, Visit visit, Instant now) {
        return new QueueEntryResponse(
                position,
                visit.getId(),
                visit.getCar().getPlateNumber(),
                visit.getCar().getBrand(),
                visit.getCar().getModel(),
                visit.getClient().getFullName(),
                visit.getClient().getPhone(),
                visit.getComplaint(),
                visit.getArrivedAt(),
                Duration.between(visit.getArrivedAt(), now).toMinutes());
    }
}

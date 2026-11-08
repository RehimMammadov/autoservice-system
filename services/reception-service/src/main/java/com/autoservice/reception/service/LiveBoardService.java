package com.autoservice.reception.service;

import com.autoservice.common.model.VisitStatus;
import com.autoservice.reception.dto.response.BayResponse;
import com.autoservice.reception.dto.response.CarsInServiceCounterResponse;
import com.autoservice.reception.dto.response.LiveBoardResponse;
import com.autoservice.reception.mapper.ServiceBayMapper;
import com.autoservice.reception.model.BayStatus;
import com.autoservice.reception.repository.ServiceBayRepository;
import com.autoservice.reception.repository.VisitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LiveBoardService {

    private final ServiceBayRepository bayRepository;
    private final VisitRepository visitRepository;
    private final ServiceBayMapper bayMapper;

    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public LiveBoardResponse snapshot() {
        return new LiveBoardResponse(counter(), bays());
    }

    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public List<BayResponse> bays() {
        return bayMapper.toResponses(bayRepository.findAllByOrderByIdAsc());
    }

    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public CarsInServiceCounterResponse counter() {
        long inBays = bayRepository.countByStatus(BayStatus.OCCUPIED);
        long freeBays = bayRepository.countByStatus(BayStatus.FREE);
        long outOfServiceBays = bayRepository.countByStatus(BayStatus.OUT_OF_SERVICE);
        return new CarsInServiceCounterResponse(
                visitRepository.countByStatusNotIn(VisitStatus.CLOSED),
                inBays,
                visitRepository.countByStatus(VisitStatus.WAITING_BAY),
                freeBays,
                outOfServiceBays,
                inBays + freeBays + outOfServiceBays,
                Instant.now());
    }
}

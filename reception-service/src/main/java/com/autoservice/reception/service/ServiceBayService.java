package com.autoservice.reception.service;

import com.autoservice.reception.dto.request.BayRequest;
import com.autoservice.reception.dto.request.BayStatusRequest;
import com.autoservice.reception.dto.response.BayResponse;
import com.autoservice.reception.entity.ServiceBay;
import com.autoservice.reception.exception.BusinessRuleException;
import com.autoservice.reception.exception.ConflictException;
import com.autoservice.reception.exception.NotFoundException;
import com.autoservice.reception.mapper.ServiceBayMapper;
import com.autoservice.reception.messaging.BayMapChangedEvent;
import com.autoservice.reception.model.BayStatus;
import com.autoservice.reception.repository.ServiceBayRepository;
import com.autoservice.reception.repository.VisitRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceBayService {

    private final ServiceBayRepository bayRepository;
    private final VisitRepository visitRepository;
    private final BayAssignmentService bayAssignmentService;
    private final ServiceBayMapper bayMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public List<BayResponse> findAll(BayStatus status) {
        List<ServiceBay> bays = status == null
                ? bayRepository.findAllByOrderByIdAsc()
                : bayRepository.findByStatusOrderByIdAsc(status);
        return bayMapper.toResponses(bays);
    }

    @Transactional(readOnly = true)
    public BayResponse findById(Long id) {
        return bayMapper.toResponse(getWithVisit(id));
    }

    @Transactional
    public BayResponse create(BayRequest request) {
        String name = request.name().trim();
        if (bayRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Bay '" + name + "' already exists");
        }
        ServiceBay bay = new ServiceBay();
        bay.setName(name);
        bay = bayRepository.save(bay);
        log.info("Service bay {} created (id={})", bay.getName(), bay.getId());
        eventPublisher.publishEvent(new BayMapChangedEvent(bay.getId()));

        bayAssignmentService.assignWaitingVisits();
        return bayMapper.toResponse(bay);
    }

    @Transactional
    public BayResponse rename(Long id, BayRequest request) {
        ServiceBay bay = getWithVisit(id);
        String name = request.name().trim();
        if (bayRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("Bay '" + name + "' already exists");
        }
        bay.setName(name);
        log.info("Service bay {} renamed to {}", id, name);
        eventPublisher.publishEvent(new BayMapChangedEvent(id));
        return bayMapper.toResponse(bay);
    }

    @Transactional
    public BayResponse changeStatus(Long id, BayStatusRequest request) {
        ServiceBay bay = getWithVisit(id);
        BayStatus target = request.status();

        if (target == BayStatus.OCCUPIED) {
            throw new BusinessRuleException("Bay cannot be occupied manually, cars are assigned automatically");
        }
        if (bay.getStatus() == BayStatus.OCCUPIED) {
            throw new ConflictException("Bay " + bay.getName() + " is occupied by visit " + bay.getCurrentVisit().getId());
        }
        if (bay.getStatus() == target) {
            return bayMapper.toResponse(bay);
        }

        bay.setStatus(target);
        bayRepository.flush();
        log.info("Service bay {} status changed to {}", bay.getName(), target);
        eventPublisher.publishEvent(new BayMapChangedEvent(id));

        if (target == BayStatus.FREE) {
            bayAssignmentService.assignWaitingVisits();
        }
        return bayMapper.toResponse(bay);
    }

    @Transactional
    public void delete(Long id) {
        ServiceBay bay = getWithVisit(id);
        if (bay.getStatus() == BayStatus.OCCUPIED) {
            throw new ConflictException("Bay " + bay.getName() + " is occupied by visit " + bay.getCurrentVisit().getId());
        }
        if (visitRepository.existsByBayId(id)) {
            throw new ConflictException("Bay " + bay.getName() + " has visit history, set it OUT_OF_SERVICE instead");
        }
        bayRepository.delete(bay);
        log.info("Service bay {} deleted", bay.getName());
        eventPublisher.publishEvent(new BayMapChangedEvent(id));
    }

    private ServiceBay getWithVisit(Long id) {
        return bayRepository.findWithVisitById(id)
                .orElseThrow(() -> new NotFoundException("Bay " + id + " not found"));
    }
}

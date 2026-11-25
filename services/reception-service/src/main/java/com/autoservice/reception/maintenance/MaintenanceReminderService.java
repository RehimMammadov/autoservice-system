package com.autoservice.reception.maintenance;

import com.autoservice.common.event.car.MaintenanceDueEvent;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.common.model.VisitStatus;
import com.autoservice.reception.dto.response.MaintenanceItemResponse;
import com.autoservice.reception.entity.Car;
import com.autoservice.reception.entity.Client;
import com.autoservice.reception.entity.MaintenanceReminder;
import com.autoservice.reception.repository.CarRepository;
import com.autoservice.reception.repository.MaintenanceReminderRepository;
import com.autoservice.reception.repository.VisitRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MaintenanceReminderService {

    private final MaintenanceService maintenanceService;
    private final CarRepository carRepository;
    private final VisitRepository visitRepository;
    private final MaintenanceReminderRepository reminderRepository;
    private final ApplicationEventPublisher eventPublisher;

    public record Outcome(boolean queued, int newItems) {

        static final Outcome NONE = new Outcome(false, 0);
    }

    @Transactional
    public Outcome remind(Long carId) {
        return carRepository.findById(carId).map(this::remind).orElse(Outcome.NONE);
    }

    @Transactional
    public Outcome remind(Car car) {
        if (visitRepository.existsByCarIdAndStatusNotIn(car.getId(), VisitStatus.CLOSED)) {
            return Outcome.NONE;
        }
        List<MaintenanceItemResponse> due = maintenanceService.plan(car, car.getMileage()).stream()
                .filter(item -> item.status().remindable())
                .toList();
        List<MaintenanceItemResponse> fresh = due.stream()
                .filter(item -> !reminderRepository.existsByCarIdAndItemAndStatusAndBasisMileage(car.getId(),
                        item.item(), item.status(), item.lastMileage()))
                .toList();
        if (fresh.isEmpty()) {
            return Outcome.NONE;
        }
        Long visitId = visitRepository.findFirstByCarIdAndStatusNotOrderByArrivedAtDesc(car.getId(),
                VisitStatus.CANCELLED).map(visit -> visit.getId()).orElse(null);
        if (visitId == null) {
            log.debug("Car {} has no visits, maintenance reminder skipped", car.getPlateNumber());
            return Outcome.NONE;
        }
        for (MaintenanceItemResponse item : fresh) {
            MaintenanceReminder reminder = new MaintenanceReminder();
            reminder.setCarId(car.getId());
            reminder.setVisitId(visitId);
            reminder.setItem(item.item());
            reminder.setStatus(item.status());
            reminder.setBasisMileage(item.lastMileage());
            reminder.setCarMileage(car.getMileage());
            reminderRepository.save(reminder);
        }
        Client owner = car.getOwner();
        eventPublisher.publishEvent(MaintenanceDueEvent.of(
                MDC.get(MessageHeaders.MDC_CORRELATION_ID),
                visitId,
                new MaintenanceDueEvent.CarInfo(car.getId(), car.getPlateNumber(), car.getBrand(), car.getModel(),
                        car.getMileage()),
                new MaintenanceDueEvent.ClientInfo(owner.getId(), owner.getFullName(), owner.getPhone(),
                        owner.getEmail()),
                due.stream().map(this::toDueItem).toList()));
        log.info("Maintenance reminder for car {} queued: {}", car.getPlateNumber(), due.stream()
                .map(item -> item.item() + "=" + item.status())
                .collect(Collectors.joining(", ")));
        return new Outcome(true, fresh.size());
    }

    private MaintenanceDueEvent.DueItem toDueItem(MaintenanceItemResponse item) {
        return new MaintenanceDueEvent.DueItem(item.item().name(), item.title(), item.status().name(),
                item.lastMileage(), item.nextMileage(), item.nextDate(), item.reason());
    }
}

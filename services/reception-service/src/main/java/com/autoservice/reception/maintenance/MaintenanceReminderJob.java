package com.autoservice.reception.maintenance;

import com.autoservice.reception.dto.response.ReminderRunResponse;
import com.autoservice.reception.repository.CarRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class MaintenanceReminderJob {

    private final CarRepository carRepository;
    private final MaintenanceReminderService reminderService;

    @Scheduled(cron = "${app.maintenance.reminder-cron}", zone = "${app.maintenance.time-zone}")
    public void scheduled() {
        ReminderRunResponse result = run();
        log.info("Daily maintenance check: {} car(s), {} email(s) queued, {} new item(s)", result.carsChecked(),
                result.emailsQueued(), result.itemsReminded());
    }

    public ReminderRunResponse run() {
        List<Long> carIds = carRepository.findAllIds();
        int emails = 0;
        int items = 0;
        for (Long carId : carIds) {
            try {
                MaintenanceReminderService.Outcome outcome = reminderService.remind(carId);
                emails += outcome.queued() ? 1 : 0;
                items += outcome.newItems();
            } catch (RuntimeException ex) {
                log.error("Maintenance reminder for car id={} failed: {}", carId, ex.getMessage(), ex);
            }
        }
        return new ReminderRunResponse(carIds.size(), emails, items);
    }
}

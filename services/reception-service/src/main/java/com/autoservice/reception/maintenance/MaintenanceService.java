package com.autoservice.reception.maintenance;

import com.autoservice.common.model.PartCategory;
import com.autoservice.common.model.VisitStatus;
import com.autoservice.reception.config.MaintenanceProperties;
import com.autoservice.reception.dto.request.MaintenanceRecordRequest;
import com.autoservice.reception.dto.request.UpdateMaintenanceRequest;
import com.autoservice.reception.dto.response.CarMaintenanceResponse;
import com.autoservice.reception.dto.response.MaintenanceItemResponse;
import com.autoservice.reception.dto.response.MaintenanceReminderResponse;
import com.autoservice.reception.entity.Car;
import com.autoservice.reception.entity.CarMaintenanceRecord;
import com.autoservice.reception.entity.Visit;
import com.autoservice.reception.entity.VisitWork;
import com.autoservice.reception.exception.BusinessRuleException;
import com.autoservice.reception.model.MaintenanceItem;
import com.autoservice.reception.model.MaintenanceSource;
import com.autoservice.reception.repository.CarMaintenanceRecordRepository;
import com.autoservice.reception.repository.MaintenanceReminderRepository;
import com.autoservice.reception.repository.VisitRepository;
import com.autoservice.reception.service.CarService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class MaintenanceService {

    private static final Set<VisitStatus> DONE = EnumSet.of(VisitStatus.READY, VisitStatus.RELEASED);

    private final CarService carService;
    private final VisitRepository visitRepository;
    private final CarMaintenanceRecordRepository recordRepository;
    private final MaintenanceReminderRepository reminderRepository;
    private final MaintenancePlanner planner;
    private final MaintenanceProperties properties;

    @Transactional(readOnly = true)
    public CarMaintenanceResponse findForCar(String plateOrVin, Integer mileage) {
        Car car = carService.getByPlate(plateOrVin);
        int current = mileage == null ? car.getMileage() : Math.max(mileage, car.getMileage());
        List<MaintenanceItemResponse> items = plan(car, current);
        List<MaintenanceReminderResponse> reminders = reminderRepository
                .findTop20ByCarIdOrderBySentAtDescIdDesc(car.getId()).stream()
                .map(reminder -> new MaintenanceReminderResponse(reminder.getVisitId(), reminder.getItem(),
                        reminder.getStatus(), reminder.getCarMileage(), reminder.getSentAt()))
                .toList();
        long due = items.stream().filter(item -> item.status().remindable()).count();
        return new CarMaintenanceResponse(car.getId(), car.getPlateNumber(), current, car.getOilIntervalKm(), due,
                items, reminders);
    }

    @Transactional
    public CarMaintenanceResponse update(String plateOrVin, UpdateMaintenanceRequest request) {
        Car car = carService.getByPlate(plateOrVin);
        car.setOilIntervalKm(request.oilIntervalKm());
        saveRecords(car, request.recordsOrEmpty());
        log.info("Maintenance settings of car {} updated: oil interval {} km, {} record(s)", car.getPlateNumber(),
                request.oilIntervalKm(), request.recordsOrEmpty().size());
        return findForCar(plateOrVin, null);
    }

    @Transactional
    public void saveRecords(Car car, List<MaintenanceRecordRequest> records) {
        for (MaintenanceRecordRequest record : records) {
            CarMaintenanceRecord.Key key = new CarMaintenanceRecord.Key();
            key.setCarId(car.getId());
            key.setItem(record.item());
            if (record.mileage() == null) {
                recordRepository.deleteById(key);
                continue;
            }
            if (record.mileage() > car.getMileage()) {
                throw new BusinessRuleException(record.item().title() + ": last done mileage " + record.mileage()
                        + " km cannot be higher than the car mileage " + car.getMileage() + " km");
            }
            CarMaintenanceRecord entity = recordRepository.findById(key)
                    .orElseGet(() -> new CarMaintenanceRecord(car.getId(), record.item()));
            if (!record.mileage().equals(entity.getMileage())) {
                entity.setMileage(record.mileage());
                entity.setRecordedAt(Instant.now());
            }
            recordRepository.save(entity);
        }
    }

    @Transactional(readOnly = true)
    public List<MaintenanceItemResponse> plan(Car car, int mileage) {
        return planner.plan(car.getFuelType(), car.getOilIntervalKm(), mileage, today(), records(car));
    }

    @Transactional(readOnly = true)
    public List<ServiceRecord> records(Car car) {
        List<ServiceRecord> records = new ArrayList<>();
        for (Visit visit : visitRepository.findByCarIdOrderByArrivedAtDesc(car.getId())) {
            if (!DONE.contains(visit.getStatus())) {
                continue;
            }
            LocalDate date = (visit.getReleasedAt() != null ? visit.getReleasedAt() : visit.getArrivedAt())
                    .atZone(properties.timeZone()).toLocalDate();
            for (VisitWork work : visit.getWorks()) {
                MaintenanceItem.byWorkCode(work.getCode()).ifPresent(item -> records.add(new ServiceRecord(item,
                        visit.getMileage(), date, visit.getId(), MaintenanceSource.SERVICE, oilFilterReplaced(work))));
            }
        }
        for (CarMaintenanceRecord record : recordRepository.findByCarId(car.getId())) {
            records.add(new ServiceRecord(record.getItem(), record.getMileage(),
                    record.getRecordedAt().atZone(properties.timeZone()).toLocalDate(), null,
                    MaintenanceSource.RECORDED, true));
        }
        return records;
    }

    public LocalDate today() {
        return LocalDate.now(properties.timeZone());
    }

    private boolean oilFilterReplaced(VisitWork work) {
        return work.getParts().stream().anyMatch(part -> part.getCategory() == PartCategory.OIL_FILTER);
    }
}

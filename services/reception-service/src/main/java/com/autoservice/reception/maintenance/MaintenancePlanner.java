package com.autoservice.reception.maintenance;

import com.autoservice.common.model.FuelType;
import com.autoservice.reception.dto.response.MaintenanceItemResponse;
import com.autoservice.reception.model.MaintenanceItem;
import com.autoservice.reception.model.MaintenanceSource;
import com.autoservice.reception.model.MaintenanceStatus;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Component
public class MaintenancePlanner {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final Comparator<ServiceRecord> LATEST = Comparator.comparingInt(ServiceRecord::mileage)
            .thenComparing(ServiceRecord::date, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparing(record -> record.source() == MaintenanceSource.SERVICE);

    public List<MaintenanceItemResponse> plan(FuelType fuelType, int oilIntervalKm, int mileage, LocalDate today,
                                              List<ServiceRecord> records) {
        Map<MaintenanceItem, ServiceRecord> latest = new EnumMap<>(MaintenanceItem.class);
        for (ServiceRecord record : records) {
            latest.merge(record.item(), record, (first, second) -> LATEST.compare(first, second) >= 0 ? first : second);
        }
        List<ServiceRecord> oilChanges = records.stream()
                .filter(record -> record.item() == MaintenanceItem.ENGINE_OIL)
                .toList();
        List<MaintenanceItemResponse> plan = new ArrayList<>();
        MaintenanceItemResponse oil = null;
        for (MaintenanceItem item : MaintenanceItem.values()) {
            if (!item.appliesTo(fuelType)) {
                continue;
            }
            MaintenanceItemResponse response = evaluate(item, latest.get(item), oilIntervalKm, mileage, today,
                    oilChanges, oil);
            if (item == MaintenanceItem.ENGINE_OIL) {
                oil = response;
            }
            plan.add(response);
        }
        return plan;
    }

    private MaintenanceItemResponse evaluate(MaintenanceItem item, ServiceRecord last, int oilIntervalKm, int mileage,
                                             LocalDate today, List<ServiceRecord> oilChanges,
                                             MaintenanceItemResponse oil) {
        if (last == null) {
            return new MaintenanceItemResponse(item, item.title(), item.workCode(), MaintenanceStatus.NO_DATA,
                    null, null, null, null, item.intervalKm(oilIntervalKm), null, null, null, "No data, recommended", null);
        }
        List<Verdict> verdicts = new ArrayList<>();
        int interval = item.intervalKm(oilIntervalKm);
        int nextMileage = last.mileage() + interval;
        int remainingKm = nextMileage - mileage;
        if (remainingKm <= 0) {
            verdicts.add(new Verdict(MaintenanceStatus.DUE, remainingKm == 0
                    ? "Due at " + km(nextMileage) : "Overdue by " + km(-remainingKm)));
        } else if (mileage >= last.mileage() + item.dueSoonKm(oilIntervalKm)) {
            verdicts.add(new Verdict(MaintenanceStatus.DUE_SOON, km(remainingKm) + " left"));
        }
        LocalDate nextDate = null;
        if (item.intervalMonths() != null && last.date() != null) {
            nextDate = last.date().plusMonths(item.intervalMonths());
            if (!today.isBefore(nextDate)) {
                verdicts.add(new Verdict(MaintenanceStatus.DUE, item.intervalMonths() + " months passed, due since "
                        + DATE.format(nextDate)));
            } else if (!today.isBefore(nextDate.minusMonths(MaintenanceItem.DUE_SOON_MONTHS))) {
                verdicts.add(new Verdict(MaintenanceStatus.DUE_SOON, "Due by " + DATE.format(nextDate)));
            }
        }
        if (item.replacedEverySecondOilChange()) {
            secondOilChange(last, oilChanges, oil).ifPresent(verdicts::add);
        }
        Verdict worst = verdicts.stream()
                .min(Comparator.comparing(Verdict::status))
                .orElse(new Verdict(MaintenanceStatus.OK, null));
        String note = item == MaintenanceItem.ENGINE_OIL && last.source() == MaintenanceSource.SERVICE
                && !last.oilFilterReplaced() ? "Oil filter was not replaced last time" : null;
        return new MaintenanceItemResponse(item, item.title(), item.workCode(), worst.status(), last.source(),
                last.mileage(), last.date(), last.visitId(), interval, nextMileage, nextDate, remainingKm, worst.reason(),
                note);
    }

    private Optional<Verdict> secondOilChange(ServiceRecord last, List<ServiceRecord> oilChanges,
                                              MaintenanceItemResponse oil) {
        long since = oilChanges.stream().filter(change -> change.mileage() > last.mileage()).count();
        if (since >= 2) {
            return Optional.of(new Verdict(MaintenanceStatus.DUE, since + " oil changes since the last replacement"));
        }
        if (since == 1 && oil != null && oil.status().remindable()) {
            return Optional.of(new Verdict(oil.status(), "Replaced every 2nd oil change, due with the next one"));
        }
        return Optional.empty();
    }

    private String km(int value) {
        return String.format(Locale.ROOT, "%,d km", value).replace(',', ' ');
    }

    private record Verdict(MaintenanceStatus status, String reason) {
    }

}

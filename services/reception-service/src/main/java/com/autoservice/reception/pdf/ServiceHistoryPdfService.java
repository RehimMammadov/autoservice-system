package com.autoservice.reception.pdf;

import com.autoservice.common.model.PartCategory;
import com.autoservice.common.model.VisitStatus;
import com.autoservice.reception.config.MaintenanceProperties;
import com.autoservice.reception.dto.response.MaintenanceItemResponse;
import com.autoservice.reception.entity.Car;
import com.autoservice.reception.entity.CarPlate;
import com.autoservice.reception.entity.Client;
import com.autoservice.reception.entity.Visit;
import com.autoservice.reception.entity.VisitWork;
import com.autoservice.reception.entity.VisitWorkPart;
import com.autoservice.reception.maintenance.MaintenanceService;
import com.autoservice.reception.model.MaintenanceSource;
import com.autoservice.reception.repository.CarPlateRepository;
import com.autoservice.reception.repository.VisitRepository;
import com.autoservice.reception.service.CarService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ServiceHistoryPdfService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final Set<VisitStatus> DONE = EnumSet.of(VisitStatus.READY, VisitStatus.RELEASED);
    private static final String OIL_CHANGE = "OIL_CHANGE";
    private static final String DASH = "-";

    private final CarService carService;
    private final VisitRepository visitRepository;
    private final CarPlateRepository carPlateRepository;
    private final MaintenanceService maintenanceService;
    private final MaintenanceProperties properties;
    private final PdfRenderer renderer;

    public record Document(String filename, byte[] content) {
    }

    @Transactional(readOnly = true)
    public Document render(String plateOrVin) {
        Car car = carService.getByPlate(plateOrVin);
        List<Visit> visits = visitRepository.findByCarIdOrderByArrivedAtDesc(car.getId());
        List<MaintenanceItemResponse> plan = maintenanceService.plan(car, car.getMileage());
        ServiceHistoryView view = new ServiceHistoryView(
                dateTime(Instant.now()),
                new ServiceHistoryView.Company(properties.companyName(), properties.companyAddress(),
                        properties.companyPhone()),
                car(car),
                owner(car.getOwner()),
                plan.stream().map(this::plan).toList(),
                plan.stream().filter(item -> item.status().remindable()).count(),
                oilChanges(visits, car.getOilIntervalKm()),
                visits.stream().map(this::visit).toList(),
                plates(car));
        byte[] pdf = renderer.render("service-history", Map.of("doc", view));
        String name = Optional.ofNullable(car.getPlateNumber()).orElse(car.getVin());
        return new Document("service-history-" + name + ".pdf", pdf);
    }

    private ServiceHistoryView.Car car(Car car) {
        String engine = car.getEngineVolume() == null
                ? car.getEnginePower() + " hp"
                : car.getEngineVolume().stripTrailingZeros().toPlainString() + " L · " + car.getEnginePower() + " hp";
        return new ServiceHistoryView.Car(
                Optional.ofNullable(car.getPlateNumber()).orElse("No plate"),
                car.getVin(),
                car.getBrand() + " " + car.getModel(),
                car.getManufactureYear() == null ? DASH : String.valueOf(car.getManufactureYear()),
                km(car.getMileage()),
                car.getFuelType() == null ? DASH : humanize(car.getFuelType().name()),
                engine,
                km(car.getOilIntervalKm()));
    }

    private ServiceHistoryView.Owner owner(Client owner) {
        return new ServiceHistoryView.Owner(owner.getFullName(), owner.getPhone(),
                owner.getEmail() == null ? DASH : owner.getEmail());
    }

    private ServiceHistoryView.Plan plan(MaintenanceItemResponse item) {
        String last = DASH;
        if (item.lastMileage() != null) {
            last = km(item.lastMileage()) + (item.lastDate() == null ? "" : " · " + date(item.lastDate()))
                    + (item.source() == MaintenanceSource.RECORDED ? " (recorded)" : " (visit #" + item.lastVisitId() + ")");
        }
        List<String> next = new ArrayList<>();
        if (item.nextMileage() != null) {
            next.add(km(item.nextMileage()));
        }
        if (item.nextDate() != null) {
            next.add(date(item.nextDate()));
        }
        String note = List.of(Optional.ofNullable(item.reason()), Optional.ofNullable(item.note())).stream()
                .flatMap(Optional::stream)
                .collect(Collectors.joining(". "));
        return new ServiceHistoryView.Plan(item.title(), humanize(item.status().name()),
                item.status().name().toLowerCase(Locale.ROOT).replace('_', '-'), last,
                next.isEmpty() ? DASH : String.join(" or ", next), note);
    }

    private List<ServiceHistoryView.OilChange> oilChanges(List<Visit> visits, int oilIntervalKm) {
        List<Visit> done = visits.stream()
                .filter(visit -> DONE.contains(visit.getStatus()))
                .filter(visit -> visit.getWorks().stream().anyMatch(work -> OIL_CHANGE.equals(work.getCode())))
                .sorted(Comparator.comparing(this::doneAt))
                .toList();
        List<ServiceHistoryView.OilChange> rows = new ArrayList<>();
        Integer previous = null;
        for (int index = 0; index < done.size(); index++) {
            Visit visit = done.get(index);
            VisitWork work = visit.getWorks().stream()
                    .filter(candidate -> OIL_CHANGE.equals(candidate.getCode()))
                    .findFirst()
                    .orElseThrow();
            Optional<VisitWorkPart> oil = part(work, PartCategory.ENGINE_OIL);
            Optional<VisitWorkPart> filter = part(work, PartCategory.OIL_FILTER);
            rows.add(new ServiceHistoryView.OilChange(
                    index + 1,
                    date(doneAt(visit)),
                    km(visit.getMileage()),
                    oil.map(part -> part.getPartName() + " × " + part.getQuantity()).orElse(DASH),
                    filter.map(VisitWorkPart::getPartName).orElse("Not replaced"),
                    previous == null ? DASH : "+" + km(visit.getMileage() - previous),
                    index == done.size() - 1 ? km(visit.getMileage() + oilIntervalKm) : DASH,
                    visit.getId()));
            previous = visit.getMileage();
        }
        Collections.reverse(rows);
        return rows;
    }

    private ServiceHistoryView.VisitRow visit(Visit visit) {
        List<String> works = visit.getWorks().stream()
                .map(work -> work.getTitle() + (work.getParts().isEmpty() ? "" : ": " + work.getParts().stream()
                        .map(part -> part.getPartName() + " × " + part.getQuantity())
                        .collect(Collectors.joining(", "))))
                .toList();
        return new ServiceHistoryView.VisitRow(
                visit.getId(),
                dateTime(visit.getArrivedAt()),
                humanize(visit.getVisitType().name()),
                visit.getPlateNumber(),
                km(visit.getMileage()),
                humanize(visit.getStatus().name()),
                visit.getReleasedAt() == null ? DASH : date(visit.getReleasedAt()),
                Optional.ofNullable(visit.getComplaint()).filter(text -> !text.isBlank()).orElse(null),
                works);
    }

    private List<String> plates(Car car) {
        List<CarPlate> records = carPlateRepository.findByCarIdOrderByAssignedAtDesc(car.getId());
        if (records.size() < 2) {
            return List.of();
        }
        return records.stream()
                .map(record -> record.getPlateNumber() + ": " + date(record.getAssignedAt()) + " - "
                        + (record.getRemovedAt() == null ? "now" : date(record.getRemovedAt())))
                .toList();
    }

    private Optional<VisitWorkPart> part(VisitWork work, PartCategory category) {
        return work.getParts().stream().filter(part -> part.getCategory() == category).findFirst();
    }

    private Instant doneAt(Visit visit) {
        return visit.getReleasedAt() != null ? visit.getReleasedAt() : visit.getArrivedAt();
    }

    private String km(Integer value) {
        return value == null ? DASH : String.format(Locale.ROOT, "%,d km", value).replace(',', ' ');
    }

    private String date(LocalDate value) {
        return DATE.format(value);
    }

    private String date(Instant value) {
        return DATE.format(value.atZone(properties.timeZone()));
    }

    private String dateTime(Instant value) {
        return DATE_TIME.format(value.atZone(properties.timeZone()));
    }

    private String humanize(String value) {
        String text = value.toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}

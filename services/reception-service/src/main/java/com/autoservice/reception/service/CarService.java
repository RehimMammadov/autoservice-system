package com.autoservice.reception.service;

import com.autoservice.reception.dto.request.CarRequest;
import com.autoservice.common.model.VisitStatus;
import com.autoservice.reception.dto.response.CarResponse;
import com.autoservice.reception.dto.response.CarSummaryResponse;
import com.autoservice.reception.dto.response.PlateRecordResponse;
import com.autoservice.reception.entity.Car;
import com.autoservice.reception.entity.CarPlate;
import com.autoservice.reception.entity.Client;
import com.autoservice.reception.exception.BusinessRuleException;
import com.autoservice.reception.exception.ConflictException;
import com.autoservice.reception.exception.NotFoundException;
import com.autoservice.reception.mapper.CarMapper;
import com.autoservice.reception.model.MaintenanceItem;
import com.autoservice.reception.repository.CarPlateRepository;
import com.autoservice.reception.repository.CarRepository;
import com.autoservice.reception.repository.VisitRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CarService {

    private final CarRepository carRepository;
    private final CarMapper carMapper;
    private final VisitRepository visitRepository;
    private final CarPlateRepository carPlateRepository;

    @Transactional
    public Car registerOrUpdate(CarRequest request, Client owner) {
        String plate = normalize(request.plateNumber());
        String vin = normalize(request.vin());
        Optional<Car> byVin = carRepository.findByVin(vin);
        carRepository.findByPlateNumber(plate)
                .filter(holder -> byVin.map(car -> !car.getId().equals(holder.getId())).orElse(true))
                .ifPresent(this::releasePlate);
        return byVin.map(car -> updateExisting(car, plate, request, owner))
                .orElseGet(() -> createNew(request, plate, vin, owner));
    }

    @Transactional(readOnly = true)
    public Car getByPlate(String plateOrVin) {
        String value = normalize(plateOrVin);
        return carRepository.findByPlateNumber(value)
                .or(() -> carRepository.findByVin(value))
                .orElseThrow(() -> new NotFoundException("Car with plate " + value + " not found"));
    }

    @Transactional(readOnly = true)
    public CarResponse findByVin(String vin) {
        String value = normalize(vin);
        return carRepository.findByVin(value)
                .map(carMapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Car with VIN " + value + " not found"));
    }

    @Transactional(readOnly = true)
    public List<PlateRecordResponse> plateHistory(Car car) {
        return carPlateRepository.findByCarIdOrderByAssignedAtDesc(car.getId()).stream()
                .map(record -> new PlateRecordResponse(record.getPlateNumber(), record.getAssignedAt(),
                        record.getRemovedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CarResponse> searchByPlate(String query) {
        String part = normalize(query);
        if (part.isEmpty()) {
            return List.of();
        }
        return carRepository.findTop10ByPlateNumberContainingOrderByPlateNumberAsc(part).stream()
                .map(carMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CarSummaryResponse> overview() {
        Map<Long, Long> visits = new HashMap<>();
        Map<Long, Instant> lastVisit = new HashMap<>();
        for (Object[] row : visitRepository.visitStatsByClientAndCar()) {
            Long carId = (Long) row[1];
            visits.merge(carId, (Long) row[2], Long::sum);
            lastVisit.merge(carId, (Instant) row[3], (first, second) -> first.isAfter(second) ? first : second);
        }
        Map<Long, VisitStatus> lastStatus = new HashMap<>();
        for (Object[] row : visitRepository.latestVisitStatusByCar()) {
            lastStatus.put((Long) row[0], (VisitStatus) row[1]);
        }
        Comparator<CarSummaryResponse> byLastVisit = Comparator.comparing(CarSummaryResponse::lastVisitAt,
                Comparator.nullsLast(Comparator.reverseOrder()));
        return carRepository.findAllByOrderByPlateNumberAsc().stream()
                .map(car -> new CarSummaryResponse(carMapper.toResponse(car), car.getOwner().getPhone(),
                        visits.getOrDefault(car.getId(), 0L), lastVisit.get(car.getId()), lastStatus.get(car.getId())))
                .sorted(byLastVisit.thenComparing(summary -> summary.car().plateNumber(),
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    private void releasePlate(Car holder) {
        if (visitRepository.existsByCarIdAndStatusNotIn(holder.getId(), VisitStatus.CLOSED)) {
            throw new ConflictException("Plate " + holder.getPlateNumber() + " is on " + holder.getBrand() + " "
                    + holder.getModel() + " (VIN " + holder.getVin() + ") that is still in service");
        }
        log.info("Plate {} removed from car id={} (VIN {})", holder.getPlateNumber(), holder.getId(), holder.getVin());
        closePlate(holder);
        holder.setPlateNumber(null);
        carRepository.saveAndFlush(holder);
    }

    private void closePlate(Car car) {
        carPlateRepository.findFirstByCarIdAndRemovedAtIsNull(car.getId())
                .ifPresent(record -> record.setRemovedAt(Instant.now()));
    }

    private void assignPlate(Car car, String plate) {
        car.setPlateNumber(plate);
        carPlateRepository.save(new CarPlate(car, plate, Instant.now()));
    }

    private Car updateExisting(Car car, String plate, CarRequest request, Client owner) {
        if (request.mileage() < car.getMileage()) {
            throw new BusinessRuleException(
                    "Mileage cannot decrease: last recorded value is " + car.getMileage() + " km");
        }
        if (!plate.equals(car.getPlateNumber())) {
            log.info("Car id={} (VIN {}) changes plate {} -> {}", car.getId(), car.getVin(), car.getPlateNumber(), plate);
            closePlate(car);
            assignPlate(car, plate);
        }
        car.setMileage(request.mileage());
        car.setFuelType(request.fuelType());
        car.setEngineVolume(request.engineVolume());
        car.setEnginePower(request.enginePower());
        if (request.oilIntervalKm() != null) {
            car.setOilIntervalKm(request.oilIntervalKm());
        }
        car.setOwner(owner);
        return car;
    }

    private Car createNew(CarRequest request, String plate, String vin, Client owner) {
        Car car = carMapper.toEntity(request);
        car.setPlateNumber(plate);
        car.setVin(vin);
        car.setOilIntervalKm(request.oilIntervalKm() != null ? request.oilIntervalKm()
                : MaintenanceItem.DEFAULT_OIL_INTERVAL);
        car.setOwner(owner);
        Car saved = carRepository.save(car);
        carPlateRepository.save(new CarPlate(saved, plate, Instant.now()));
        log.info("New car registered: id={}, plate={}", saved.getId(), saved.getPlateNumber());
        return saved;
    }

    private String normalize(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }
}

package com.autoservice.reception.service;

import com.autoservice.reception.dto.request.CarRequest;
import com.autoservice.reception.dto.response.CarResponse;
import com.autoservice.reception.entity.Car;
import com.autoservice.reception.entity.Client;
import com.autoservice.reception.exception.BusinessRuleException;
import com.autoservice.reception.exception.ConflictException;
import com.autoservice.reception.exception.NotFoundException;
import com.autoservice.reception.mapper.CarMapper;
import com.autoservice.reception.repository.CarRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class CarService {

    private final CarRepository carRepository;
    private final CarMapper carMapper;

    @Transactional
    public Car registerOrUpdate(CarRequest request, Client owner) {
        String plate = normalize(request.plateNumber());
        String vin = normalize(request.vin());
        return carRepository.findByPlateNumber(plate)
                .map(car -> updateExisting(car, vin, request, owner))
                .orElseGet(() -> createNew(request, plate, vin, owner));
    }

    @Transactional(readOnly = true)
    public Car getByPlate(String plateNumber) {
        String plate = normalize(plateNumber);
        return carRepository.findByPlateNumber(plate)
                .orElseThrow(() -> new NotFoundException("Car with plate " + plate + " not found"));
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

    private Car updateExisting(Car car, String vin, CarRequest request, Client owner) {
        if (!car.getVin().equals(vin)) {
            throw new ConflictException("Plate " + car.getPlateNumber() + " is registered with another VIN");
        }
        if (request.mileage() < car.getMileage()) {
            throw new BusinessRuleException(
                    "Mileage cannot decrease: last recorded value is " + car.getMileage() + " km");
        }
        car.setMileage(request.mileage());
        car.setFuelType(request.fuelType());
        car.setEngineVolume(request.engineVolume());
        car.setEnginePower(request.enginePower());
        car.setOwner(owner);
        return car;
    }

    private Car createNew(CarRequest request, String plate, String vin, Client owner) {
        if (carRepository.existsByVin(vin)) {
            throw new ConflictException("Car with VIN " + vin + " is already registered with another plate");
        }
        Car car = carMapper.toEntity(request);
        car.setPlateNumber(plate);
        car.setVin(vin);
        car.setOwner(owner);
        Car saved = carRepository.save(car);
        log.info("New car registered: id={}, plate={}", saved.getId(), saved.getPlateNumber());
        return saved;
    }

    private String normalize(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }
}

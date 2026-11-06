package com.autoservice.reception.repository;

import com.autoservice.reception.entity.Car;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CarRepository extends JpaRepository<Car, Long> {

    @EntityGraph(attributePaths = "owner")
    Optional<Car> findByPlateNumber(String plateNumber);

    boolean existsByVin(String vin);
}

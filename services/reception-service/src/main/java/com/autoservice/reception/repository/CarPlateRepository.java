package com.autoservice.reception.repository;

import com.autoservice.reception.entity.CarPlate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CarPlateRepository extends JpaRepository<CarPlate, Long> {

    Optional<CarPlate> findFirstByCarIdAndRemovedAtIsNull(Long carId);

    List<CarPlate> findByCarIdOrderByAssignedAtDesc(Long carId);
}

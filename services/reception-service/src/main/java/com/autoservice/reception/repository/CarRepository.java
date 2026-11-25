package com.autoservice.reception.repository;

import com.autoservice.reception.entity.Car;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CarRepository extends JpaRepository<Car, Long> {

    @EntityGraph(attributePaths = "owner")
    Optional<Car> findByPlateNumber(String plateNumber);

    @EntityGraph(attributePaths = "owner")
    Optional<Car> findByVin(String vin);

    @EntityGraph(attributePaths = "owner")
    List<Car> findAllByOrderByPlateNumberAsc();

    List<Car> findByOwnerIdOrderByPlateNumberAsc(Long ownerId);

    @Query("select c.id from Car c order by c.id")
    List<Long> findAllIds();

    @EntityGraph(attributePaths = "owner")
    List<Car> findTop10ByPlateNumberContainingOrderByPlateNumberAsc(String plateNumber);
}

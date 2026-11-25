package com.autoservice.reception.repository;

import com.autoservice.reception.entity.CarMaintenanceRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CarMaintenanceRecordRepository
        extends JpaRepository<CarMaintenanceRecord, CarMaintenanceRecord.Key> {

    List<CarMaintenanceRecord> findByCarId(Long carId);
}

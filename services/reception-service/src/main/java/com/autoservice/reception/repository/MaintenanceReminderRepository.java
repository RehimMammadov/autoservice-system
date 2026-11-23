package com.autoservice.reception.repository;

import com.autoservice.reception.entity.MaintenanceReminder;
import com.autoservice.reception.model.MaintenanceItem;
import com.autoservice.reception.model.MaintenanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MaintenanceReminderRepository extends JpaRepository<MaintenanceReminder, Long> {

    boolean existsByCarIdAndItemAndStatusAndBasisMileage(Long carId, MaintenanceItem item, MaintenanceStatus status,
                                                         Integer basisMileage);

    List<MaintenanceReminder> findTop20ByCarIdOrderBySentAtDescIdDesc(Long carId);
}

package com.autoservice.reception.repository;

import com.autoservice.reception.entity.ServiceWork;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ServiceWorkRepository extends JpaRepository<ServiceWork, String> {

    List<ServiceWork> findByActiveTrueOrderBySortOrderAsc();
}

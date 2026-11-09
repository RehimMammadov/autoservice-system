package com.autoservice.billing.repository;

import com.autoservice.billing.entity.ProcessedCommand;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProcessedCommandRepository extends JpaRepository<ProcessedCommand, UUID> {
}

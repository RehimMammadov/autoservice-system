package com.autoservice.notification.repository;

import com.autoservice.notification.entity.VisitContact;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VisitContactRepository extends JpaRepository<VisitContact, Long> {
}

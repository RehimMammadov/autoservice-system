package com.autoservice.notification.repository;

import com.autoservice.notification.entity.StaffInbox;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StaffInboxRepository extends JpaRepository<StaffInbox, String> {
}

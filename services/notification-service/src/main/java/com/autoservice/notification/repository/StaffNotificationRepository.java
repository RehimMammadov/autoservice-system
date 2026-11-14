package com.autoservice.notification.repository;

import com.autoservice.notification.entity.StaffNotification;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface StaffNotificationRepository extends JpaRepository<StaffNotification, Long> {

    @Query("""
            select distinct n from StaffNotification n join n.roles r
            where r in :roles
            order by n.createdAt desc
            """)
    List<StaffNotification> findForRoles(Collection<String> roles, Pageable page);

    @Query("""
            select count(distinct n) from StaffNotification n join n.roles r
            where r in :roles and n.createdAt > :since
            """)
    long countNewerForRoles(Collection<String> roles, Instant since);
}

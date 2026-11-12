package com.autoservice.notification.repository;

import com.autoservice.notification.entity.Notification;
import com.autoservice.notification.model.NotificationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @Query("""
            select n from Notification n
            where (:visitId is null or n.visitId = :visitId)
              and (:clientId is null or n.clientId = :clientId)
              and (:status is null or n.status = :status)
            order by n.createdAt desc, n.id desc
            """)
    List<Notification> search(@Param("visitId") Long visitId,
                              @Param("clientId") Long clientId,
                              @Param("status") NotificationStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select n from Notification n
            where n.status = com.autoservice.notification.model.NotificationStatus.PENDING
               or (n.status = com.autoservice.notification.model.NotificationStatus.FAILED and n.attempts < :maxAttempts)
            order by n.id
            """)
    List<Notification> findDue(@Param("maxAttempts") int maxAttempts, Pageable page);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from Notification n where n.id = :id")
    Optional<Notification> findForUpdateById(@Param("id") Long id);
}

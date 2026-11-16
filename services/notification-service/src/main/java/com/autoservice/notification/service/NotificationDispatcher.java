package com.autoservice.notification.service;

import com.autoservice.notification.config.NotificationProperties;
import com.autoservice.notification.entity.Notification;
import com.autoservice.notification.model.Channel;
import com.autoservice.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationDispatcher {

    private final NotificationRepository notificationRepository;
    private final NotificationProperties properties;
    private final EmailSender emailSender;

    @Scheduled(fixedDelayString = "${app.notification.dispatch-interval}")
    @Transactional
    public void dispatch() {
        List<Notification> due = notificationRepository.findDue(properties.maxAttempts(),
                PageRequest.of(0, properties.batchSize()));
        due.forEach(this::send);
    }

    private void send(Notification notification) {
        try {
            if (notification.getChannel() == Channel.EMAIL) {
                emailSender.send(notification);
            } else {
                log.info("SMS to {}: {} | {}", notification.getRecipient(), notification.getSubject(),
                        notification.getBody().replace('\n', ' '));
            }
            notification.markSent(Instant.now());
            log.info("{} #{} for visit {} sent by {} to {}", notification.getType(), notification.getId(),
                    notification.getVisitId(), notification.getChannel(), notification.getRecipient());
        } catch (RuntimeException ex) {
            notification.markFailed(ex.getMessage());
            log.warn("{} #{} for visit {} failed (attempt {} of {}): {}", notification.getType(),
                    notification.getId(), notification.getVisitId(), notification.getAttempts(),
                    properties.maxAttempts(), ex.getMessage());
        }
    }
}

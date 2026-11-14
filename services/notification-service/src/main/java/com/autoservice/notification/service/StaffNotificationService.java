package com.autoservice.notification.service;

import com.autoservice.common.event.DomainEvent;
import com.autoservice.common.event.car.CarArrivedEvent;
import com.autoservice.notification.dto.StaffInboxResponse;
import com.autoservice.notification.dto.StaffNotificationResponse;
import com.autoservice.notification.entity.StaffInbox;
import com.autoservice.notification.entity.StaffNotification;
import com.autoservice.notification.entity.VisitContact;
import com.autoservice.notification.repository.StaffInboxRepository;
import com.autoservice.notification.repository.StaffNotificationRepository;
import com.autoservice.notification.repository.VisitContactRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class StaffNotificationService {

    public static final int INBOX_SIZE = 30;

    private final StaffNotificationComposer composer;
    private final StaffNotificationRepository notificationRepository;
    private final StaffInboxRepository inboxRepository;
    private final VisitContactRepository contactRepository;

    @Transactional
    public void onEvent(DomainEvent event) {
        composer.compose(event, carOf(event)).ifPresent(message -> {
            StaffNotification notification = new StaffNotification();
            notification.setEventId(event.eventId());
            notification.setType(message.type());
            notification.setTitle(cut(message.title(), 200));
            notification.setMessage(cut(message.message(), 500));
            notification.setLink(message.link());
            notification.setVisitId(event.visitId());
            notification.setRoles(new HashSet<>(message.roles()));
            notificationRepository.save(notification);
            log.info("Staff notification {} for {}: {}", message.type(), message.roles(), message.title());
        });
    }

    @Transactional(readOnly = true)
    public StaffInboxResponse inbox(String username, String rolesHeader) {
        Set<String> roles = roles(rolesHeader);
        Instant lastRead = lastRead(username);
        if (roles.isEmpty()) {
            return new StaffInboxResponse(0, lastRead, List.of());
        }
        List<StaffNotificationResponse> items = notificationRepository
                .findForRoles(roles, PageRequest.of(0, INBOX_SIZE)).stream()
                .map(notification -> toResponse(notification, lastRead))
                .toList();
        return new StaffInboxResponse(notificationRepository.countNewerForRoles(roles, lastRead), lastRead, items);
    }

    @Transactional
    public StaffInboxResponse markRead(String username, String rolesHeader) {
        StaffInbox inbox = inboxRepository.findById(username).orElseGet(() -> new StaffInbox(username, Instant.EPOCH));
        inbox.setLastReadAt(Instant.now());
        inboxRepository.save(inbox);
        return inbox(username, rolesHeader);
    }

    private Instant lastRead(String username) {
        return inboxRepository.findById(username).map(StaffInbox::getLastReadAt).orElse(Instant.EPOCH);
    }

    private StaffNotificationResponse toResponse(StaffNotification notification, Instant lastRead) {
        return new StaffNotificationResponse(notification.getId(), notification.getType(), notification.getTitle(),
                notification.getMessage(), notification.getLink(), notification.getVisitId(),
                notification.getCreatedAt(), notification.getCreatedAt().isAfter(lastRead));
    }

    private String carOf(DomainEvent event) {
        if (event instanceof CarArrivedEvent arrived) {
            String car = (arrived.brand() + " " + arrived.model()).trim();
            return car + " " + arrived.plateNumber();
        }
        if (event.visitId() == null) {
            return null;
        }
        return contactRepository.findById(event.visitId())
                .map(VisitContact::vehicle)
                .orElse("visit #" + event.visitId());
    }

    private Set<String> roles(String header) {
        if (header == null || header.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(header.split(","))
                .map(String::trim)
                .filter(role -> !role.isEmpty())
                .collect(Collectors.toSet());
    }

    private String cut(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max - 3) + "...";
    }
}

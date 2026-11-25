package com.autoservice.notification.service;

import com.autoservice.common.event.DomainEvent;
import com.autoservice.common.event.car.CarArrivedEvent;
import com.autoservice.common.event.car.CarAssignedToBayEvent;
import com.autoservice.common.event.car.MaintenanceDueEvent;
import com.autoservice.notification.dto.NotificationResponse;
import com.autoservice.notification.entity.Notification;
import com.autoservice.notification.entity.VisitContact;
import com.autoservice.notification.exception.ConflictException;
import com.autoservice.notification.exception.NotFoundException;
import com.autoservice.notification.model.Channel;
import com.autoservice.notification.model.NotificationStatus;
import com.autoservice.notification.repository.NotificationRepository;
import com.autoservice.notification.repository.VisitContactRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final VisitContactRepository contactRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationComposer composer;

    @Transactional
    public void onEvent(DomainEvent event) {
        if (event.visitId() == null) {
            return;
        }
        VisitContact contact = remember(event);
        composer.compose(event, contact).ifPresent(message -> {
            Notification notification = new Notification();
            notification.setEventId(event.eventId());
            notification.setEventType(event.getClass().getSimpleName());
            notification.setType(message.type());
            notification.setVisitId(event.visitId());
            notification.setClientId(contact.getClientId());
            notification.setPlateNumber(contact.getVisitId() == null ? null : contact.getPlateNumber());
            notification.setSubject(message.subject());
            route(notification, contact, message);
            notificationRepository.save(notification);
            log.info("{} for visit {} queued: {} to {} ({})", message.type(), event.visitId(),
                    notification.getChannel(), notification.getRecipient(), notification.getStatus());
        });
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> findAll(Long visitId, Long clientId, NotificationStatus status) {
        return notificationRepository.search(visitId, clientId, status).stream()
                .map(NotificationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public NotificationResponse findById(Long id) {
        return notificationRepository.findById(id)
                .map(NotificationResponse::from)
                .orElseThrow(() -> new NotFoundException("Notification " + id + " not found"));
    }

    @Transactional
    public NotificationResponse retry(Long id) {
        Notification notification = notificationRepository.findForUpdateById(id)
                .orElseThrow(() -> new NotFoundException("Notification " + id + " not found"));
        if (notification.getStatus() != NotificationStatus.FAILED) {
            throw new ConflictException("Notification " + id + " is " + notification.getStatus()
                    + ", only FAILED notifications can be sent again");
        }
        notification.requeue();
        log.info("Notification {} for visit {} queued again", id, notification.getVisitId());
        return NotificationResponse.from(notification);
    }

    private VisitContact remember(DomainEvent event) {
        if (event instanceof CarArrivedEvent arrived) {
            VisitContact contact = contactRepository.findById(arrived.visitId()).orElseGet(VisitContact::new);
            contact.setVisitId(arrived.visitId());
            contact.setClientId(arrived.clientId());
            contact.setClientName(arrived.clientName());
            contact.setEmail(blankToNull(arrived.clientEmail()));
            contact.setPhone(blankToNull(arrived.clientPhone()));
            contact.setPlateNumber(arrived.plateNumber());
            contact.setCar(join(arrived.brand(), arrived.model()));
            return contactRepository.save(contact);
        }
        if (event instanceof MaintenanceDueEvent due) {
            VisitContact contact = new VisitContact();
            contact.setVisitId(due.visitId());
            contact.setClientId(due.clientId());
            contact.setClientName(due.clientName());
            contact.setEmail(blankToNull(due.clientEmail()));
            contact.setPhone(blankToNull(due.clientPhone()));
            contact.setPlateNumber(due.plateNumber() == null ? "visit #" + due.visitId() : due.plateNumber());
            contact.setCar(join(due.brand(), due.model()));
            return contact;
        }
        VisitContact contact = contactRepository.findById(event.visitId()).orElseGet(() -> unknown(event));
        if (event instanceof CarAssignedToBayEvent bay && contact.getVisitId() != null) {
            contact.setBayName(bay.bayName());
        }
        return contact;
    }

    private void route(Notification notification, VisitContact contact, NotificationComposer.Message message) {
        List<String> lines = new ArrayList<>();
        lines.add("Hello " + contact.firstName() + ",");
        lines.addAll(message.lines());
        notification.setBody(String.join("\n", lines));
        if (contact.getVisitId() == null) {
            skip(notification, "Visit " + notification.getVisitId() + " is unknown: no contact data");
        } else if (contact.getEmail() != null) {
            notification.setChannel(Channel.EMAIL);
            notification.setRecipient(contact.getEmail());
            notification.setStatus(NotificationStatus.PENDING);
        } else if (contact.getPhone() != null) {
            notification.setChannel(Channel.SMS);
            notification.setRecipient(contact.getPhone());
            notification.setStatus(NotificationStatus.PENDING);
        } else {
            skip(notification, "Client has neither email nor phone");
        }
    }

    private void skip(Notification notification, String reason) {
        notification.setChannel(Channel.NONE);
        notification.setStatus(NotificationStatus.SKIPPED);
        notification.setLastError(reason);
    }

    private VisitContact unknown(DomainEvent event) {
        VisitContact contact = new VisitContact();
        contact.setPlateNumber("visit #" + event.visitId());
        return contact;
    }

    private String join(String brand, String model) {
        String car = ((brand == null ? "" : brand) + " " + (model == null ? "" : model)).trim();
        return car.isEmpty() ? null : car;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

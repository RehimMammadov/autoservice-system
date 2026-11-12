package com.autoservice.notification.service;

import com.autoservice.notification.config.NotificationProperties;
import com.autoservice.notification.entity.Notification;
import com.autoservice.notification.entity.VisitContact;
import com.autoservice.notification.model.NotificationType;
import com.autoservice.notification.repository.VisitContactRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

@Component
@RequiredArgsConstructor
public class EmailSender {

    private static final String DOMAIN = "autoservice.local";

    private final JavaMailSenderImpl mailSender;
    private final TemplateEngine templateEngine;
    private final NotificationProperties properties;
    private final VisitContactRepository contactRepository;

    public void send(Notification notification) {
        List<String> lines = Arrays.asList(notification.getBody().split("\n"));
        Context context = new Context();
        context.setVariable("subject", notification.getSubject());
        context.setVariable("greeting", lines.getFirst());
        context.setVariable("lines", lines.subList(1, lines.size()));
        context.setVariable("visitId", notification.getVisitId());
        context.setVariable("plateNumber", notification.getPlateNumber());
        context.setVariable("company", properties);
        String html = templateEngine.process("email/notification", context);

        boolean threadStart = notification.getType() == NotificationType.CAR_ARRIVED;
        String threadId = threadId(notification.getVisitId());
        try {
            MimeMessage message = new ThreadedMessage(mailSender.getSession(),
                    threadStart ? threadId : messageId(notification));
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.from());
            helper.setTo(notification.getRecipient());
            helper.setSubject((threadStart ? "" : "Re: ") + threadSubject(notification));
            if (!threadStart) {
                message.setHeader("In-Reply-To", threadId);
                message.setHeader("References", threadId);
            }
            helper.setText(notification.getBody() + "\n\n" + properties.companyName() + " · "
                    + properties.companyPhone(), html);
            mailSender.send(message);
        } catch (MessagingException ex) {
            throw new MailSendException("Cannot build email for notification " + notification.getId(), ex);
        }
    }

    private String threadSubject(Notification notification) {
        String vehicle = contactRepository.findById(notification.getVisitId())
                .map(VisitContact::vehicle)
                .orElse(notification.getPlateNumber());
        return "Visit #" + notification.getVisitId() + (vehicle == null ? "" : " · " + vehicle) + " · "
                + properties.companyName();
    }

    private String threadId(Long visitId) {
        return "<visit-" + visitId + "@" + DOMAIN + ">";
    }

    private String messageId(Notification notification) {
        return "<visit-" + notification.getVisitId() + "-" + notification.getId() + "@" + DOMAIN + ">";
    }

    private static final class ThreadedMessage extends MimeMessage {

        private final String messageId;

        ThreadedMessage(Session session, String messageId) {
            super(session);
            this.messageId = messageId;
        }

        @Override
        protected void updateMessageID() throws MessagingException {
            setHeader("Message-ID", messageId);
        }
    }
}

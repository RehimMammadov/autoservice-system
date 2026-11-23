package com.autoservice.notification.service;

import com.autoservice.common.event.DomainEvent;
import com.autoservice.common.event.billing.InvoiceStatusChangedEvent;
import com.autoservice.common.event.car.CarArrivedEvent;
import com.autoservice.common.event.car.CarAssignedToBayEvent;
import com.autoservice.common.event.car.CarReleasedEvent;
import com.autoservice.common.event.car.MaintenanceDueEvent;
import com.autoservice.common.event.car.VisitCancelledEvent;
import com.autoservice.common.event.parts.PartsArrivedEvent;
import com.autoservice.common.event.parts.PartsUnavailableEvent;
import com.autoservice.common.event.parts.PricedPartLine;
import com.autoservice.common.event.repair.EstimateApprovedEvent;
import com.autoservice.common.event.repair.EstimateSentEvent;
import com.autoservice.common.event.repair.RepairCompletedEvent;
import com.autoservice.common.event.repair.RepairStartedEvent;
import com.autoservice.notification.config.NotificationProperties;
import com.autoservice.notification.entity.VisitContact;
import com.autoservice.notification.model.NotificationType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class NotificationComposer {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final NotificationProperties properties;

    public record Message(NotificationType type, String subject, List<String> lines) {

        public String body() {
            return String.join("\n", lines);
        }
    }

    public Optional<Message> compose(DomainEvent event, VisitContact contact) {
        String car = contact.vehicle();
        return Optional.ofNullable(switch (event) {
            case CarArrivedEvent arrived -> arrived(arrived, contact);
            case CarAssignedToBayEvent bay -> new Message(NotificationType.CAR_IN_BAY,
                    car + " is in " + bay.bayName(),
                    List.of("Your car took " + bay.bayName() + " and the mechanic has started the inspection.",
                            "We will send you the estimate as soon as the inspection is completed."));
            case EstimateSentEvent estimate -> new Message(NotificationType.ESTIMATE_READY,
                    "Estimate for " + car + " is ready",
                    List.of("The inspection of your car is completed.",
                            "Estimate: " + hours(estimate.laborHours()) + " of labor and "
                                    + estimate.partLines() + " part line(s).",
                            "Please call us at " + properties.companyPhone() + " to approve the works."));
            case EstimateApprovedEvent decided -> decided(decided, car);
            case PartsUnavailableEvent unavailable -> unavailable.missingParts().isEmpty() ? null
                    : new Message(NotificationType.PARTS_ORDERED, "Parts for " + car + " are ordered",
                    List.of("Some parts are not in stock and were ordered from the supplier: "
                                    + names(unavailable.missingParts()) + ".",
                            "We will let you know when they arrive."));
            case PartsArrivedEvent arrived -> !arrived.fullyReserved() ? null
                    : new Message(NotificationType.PARTS_ARRIVED, "Parts for " + car + " have arrived",
                    List.of("All parts for your car are in stock now. The repair will start soon."));
            case RepairStartedEvent started -> new Message(NotificationType.REPAIR_STARTED,
                    "Repair of " + car + " has started",
                    List.of("The mechanic has started working on your car.",
                            "Estimated ready time: " + time(started.estimatedCompletion()) + "."));
            case RepairCompletedEvent ignored -> new Message(NotificationType.CAR_READY, car + " is ready",
                    List.of("The repair of your car is completed.",
                            "You can pick it up at " + properties.companyName() + ", "
                                    + properties.companyAddress() + ".",
                            "The invoice will be sent to you shortly."));
            case InvoiceStatusChangedEvent invoice -> invoice.discountChanged() && !"PAID".equals(invoice.status())
                    ? null : invoice(invoice, car);
            case CarReleasedEvent ignored -> new Message(NotificationType.CAR_RELEASED,
                    "Thank you for visiting " + properties.companyName(),
                    List.of("Your " + car + " was handed over to you.",
                            "Thank you for choosing us. Drive safely!"));
            case VisitCancelledEvent cancelled -> new Message(NotificationType.VISIT_CANCELLED,
                    "Visit for " + car + " is cancelled",
                    List.of("Your visit #" + cancelled.visitId() + " was cancelled: " + cancelled.reason() + "."));
            case MaintenanceDueEvent due -> maintenance(due, car);
            default -> null;
        });
    }

    private Message arrived(CarArrivedEvent event, VisitContact contact) {
        List<String> lines = new ArrayList<>();
        lines.add("Your " + contact.vehicle() + " is registered at " + properties.companyName()
                + ", visit #" + event.visitId() + ".");
        if (!event.worksOrEmpty().isEmpty()) {
            lines.add("Ordered works: " + event.worksOrEmpty().stream()
                    .map(CarArrivedEvent.OrderedWork::title)
                    .collect(Collectors.joining(", ")) + ".");
        }
        if (event.complaint() != null && !event.complaint().isBlank()) {
            lines.add("Your note: \"" + event.complaint().trim() + "\".");
        }
        lines.add("We will let you know when the car takes a service bay.");
        return new Message(NotificationType.CAR_ARRIVED, "We received your " + contact.vehicle(), lines);
    }

    private Message maintenance(MaintenanceDueEvent event, String car) {
        if (event.itemsOrEmpty().isEmpty()) {
            return null;
        }
        List<String> lines = new ArrayList<>();
        lines.add("According to the service history of your " + car + " (" + km(event.mileage())
                + "), these maintenance works are due:");
        event.itemsOrEmpty().forEach(item -> lines.add("• " + item.title() + ": " + dueText(item)));
        lines.add("We can do them in one visit. Please call us at " + properties.companyPhone()
                + " to book a time.");
        boolean overdue = event.itemsOrEmpty().stream().anyMatch(MaintenanceDueEvent.DueItem::overdue);
        return new Message(NotificationType.MAINTENANCE_DUE,
                (overdue ? "Maintenance is due for " : "Maintenance soon for ") + car, lines);
    }

    private String dueText(MaintenanceDueEvent.DueItem item) {
        if (item.overdue()) {
            return "due now" + (item.reason() == null || item.reason().isBlank() ? "" : " (" + item.reason() + ")");
        }
        List<String> next = new ArrayList<>();
        if (item.nextMileage() != null) {
            next.add("at " + km(item.nextMileage()));
        }
        if (item.nextDate() != null) {
            next.add("by " + DATE.format(item.nextDate()));
        }
        String when = next.isEmpty() ? "" : ", planned " + String.join(" or ", next);
        String reason = item.reason() == null || item.reason().isBlank() ? "" : " (" + item.reason() + ")";
        return "due soon" + when + reason;
    }

    private String km(Integer value) {
        return value == null ? "-" : String.format(Locale.ROOT, "%,d km", value).replace(',', ' ');
    }

    private Message decided(EstimateApprovedEvent event, String car) {
        if (event.rejectedByClient()) {
            return new Message(NotificationType.REPAIR_DECLINED, "Repair of " + car + " is declined",
                    List.of("You declined the proposed works.",
                            "Your car is ready to be picked up."));
        }
        List<String> lines = new ArrayList<>();
        lines.add(event.approvedFaultIds().size() + " work(s) approved, " + hours(event.approvedLaborHours())
                + " of labor.");
        if (!event.rejectedFaultIds().isEmpty()) {
            lines.add(event.rejectedFaultIds().size() + " work(s) declined.");
        }
        if (event.estimatedCompletion() != null) {
            lines.add("Estimated ready time: " + time(event.estimatedCompletion()) + ".");
        }
        return new Message(NotificationType.WORKS_APPROVED, "Works for " + car + " are approved", lines);
    }

    private Message invoice(InvoiceStatusChangedEvent event, String car) {
        String currency = event.currency() == null ? "" : " " + event.currency();
        return switch (event.status()) {
            case "PAID" -> new Message(NotificationType.INVOICE_PAID, "Invoice " + event.invoiceNumber() + " is paid",
                    paidLines(event, car, currency));
            case "PARTIALLY_PAID" -> new Message(NotificationType.PAYMENT_RECEIVED,
                    "Payment received for " + event.invoiceNumber(),
                    List.of("We received your payment for invoice " + event.invoiceNumber() + ".",
                            "Remaining amount: " + money(event.amountDue()) + currency + "."));
            default -> new Message(NotificationType.INVOICE_ISSUED, "Invoice " + event.invoiceNumber() + " for " + car,
                    List.of("Invoice " + event.invoiceNumber() + " is issued: " + money(event.total()) + currency + ".",
                            "Amount due: " + money(event.amountDue()) + currency + ".",
                            "You can pay by cash, card or bank transfer."));
        };
    }

    private List<String> paidLines(InvoiceStatusChangedEvent event, String car, String currency) {
        List<String> lines = new ArrayList<>();
        lines.add("Invoice " + event.invoiceNumber() + " for " + car + " is paid in full: " + money(event.total())
                + currency + ".");
        if (event.bonusEarned() != null && event.bonusEarned() > 0) {
            lines.add("You earned " + event.bonusEarned() + " bonuses"
                    + (event.bonusBalance() == null ? "." : ", your balance is " + event.bonusBalance() + " bonuses.")
                    + " Use them for a discount on your next visit.");
        }
        lines.add("Thank you!");
        return lines;
    }

    private String names(List<PricedPartLine> parts) {
        return parts.stream()
                .map(part -> (part.partName() != null ? part.partName() : part.partNumber()) + " ×" + part.quantity())
                .collect(Collectors.joining(", "));
    }

    private String hours(BigDecimal hours) {
        return hours == null ? "0 h" : hours.stripTrailingZeros().toPlainString() + " h";
    }

    private String money(BigDecimal amount) {
        return amount == null ? "0.00" : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private String time(Instant instant) {
        return instant == null ? "to be confirmed" : TIME.format(instant.atZone(properties.timeZone()));
    }
}

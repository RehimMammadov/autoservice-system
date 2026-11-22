package com.autoservice.notification.service;

import com.autoservice.common.event.billing.InvoiceStatusChangedEvent;
import com.autoservice.common.event.car.MaintenanceDueEvent;
import com.autoservice.notification.config.NotificationProperties;
import com.autoservice.notification.entity.VisitContact;
import com.autoservice.notification.model.NotificationType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationComposerTest {

    private final NotificationComposer composer = new NotificationComposer(new NotificationProperties(
            "AutoService <no-reply@autoservice.local>", "AutoService Baku", "+994 12 555 00 00",
            "25 Heydar Aliyev Ave", ZoneId.of("Asia/Baku"), 3, Duration.ofSeconds(2), 20));

    @Test
    void tellsTheClientHowManyBonusesThePaidInvoiceEarned() {
        NotificationComposer.Message message = composer.compose(invoice("PAID", 760, 2560, false), contact())
                .orElseThrow();

        assertThat(message.type()).isEqualTo(NotificationType.INVOICE_PAID);
        assertThat(message.lines()).contains(
                "You earned 760 bonuses, your balance is 2560 bonuses. Use them for a discount on your next visit.");
    }

    @Test
    void doesNotMentionBonusesWhenNothingWasEarned() {
        NotificationComposer.Message message = composer.compose(invoice("PAID", 0, 300, false), contact())
                .orElseThrow();

        assertThat(message.body()).doesNotContain("bonuses");
    }

    @Test
    void sendsNoEmailWhenTheCashierOnlyChangesTheBonusDiscount() {
        assertThat(composer.compose(invoice("UNPAID", null, 1800, true), contact())).isEmpty();
        assertThat(composer.compose(invoice("PAID", 720, 1520, true), contact())).isPresent();
    }

    @Test
    void listsEveryDueMaintenanceWorkInOneEmail() {
        MaintenanceDueEvent event = MaintenanceDueEvent.of("c-1", 14L,
                new MaintenanceDueEvent.CarInfo(6L, "90-BN-001", "Toyota", "Camry", 61000),
                new MaintenanceDueEvent.ClientInfo(7L, "Bonus Client", "+994501239900", "client@example.test"),
                List.of(
                        new MaintenanceDueEvent.DueItem("ENGINE_OIL", "Engine oil and filter", "DUE", 50000, 60000,
                                null, "Overdue by 1 000 km"),
                        new MaintenanceDueEvent.DueItem("CABIN_FILTER", "Cabin filter", "DUE_SOON", 45000, 65000,
                                LocalDate.of(2027, 1, 10), "Due by 10.01.2027")));

        NotificationComposer.Message message = composer.compose(event, contact()).orElseThrow();

        assertThat(message.type()).isEqualTo(NotificationType.MAINTENANCE_DUE);
        assertThat(message.subject()).startsWith("Maintenance is due for");
        assertThat(message.lines()).anyMatch(line -> line.startsWith("• Engine oil and filter: due now"))
                .anyMatch(line -> line.startsWith("• Cabin filter:"));
    }

    private InvoiceStatusChangedEvent invoice(String status, Integer earned, Integer balance, boolean discountChanged) {
        return InvoiceStatusChangedEvent.of("c-1", 14L, "INV-000014", status, new BigDecimal("760.00"),
                BigDecimal.ZERO, "AZN", earned, balance, discountChanged);
    }

    private VisitContact contact() {
        VisitContact contact = new VisitContact();
        contact.setVisitId(14L);
        contact.setClientName("Bonus Client");
        contact.setPlateNumber("90-BN-001");
        contact.setCar("Toyota Camry");
        return contact;
    }
}

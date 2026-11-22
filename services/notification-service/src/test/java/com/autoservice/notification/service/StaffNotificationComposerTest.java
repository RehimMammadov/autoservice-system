package com.autoservice.notification.service;

import com.autoservice.common.event.billing.InvoiceStatusChangedEvent;
import com.autoservice.common.event.parts.PartRequestChangedEvent;
import com.autoservice.notification.model.StaffNotificationType;
import com.autoservice.notification.service.StaffNotificationComposer.StaffMessage;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class StaffNotificationComposerTest {

    private static final String CAR = "Audi A6 90-GT-001";

    private final StaffNotificationComposer composer = new StaffNotificationComposer();

    @Test
    void asksTheWarehouseToCancelTheOpenOrderOfARequestClosedByTheInspection() {
        StaffMessage message = compose(request("REJECTED", "Inspection completed without this part", 6L, true));

        assertThat(message.type()).isEqualTo(StaffNotificationType.PART_REQUEST_CLOSED);
        assertThat(message.message()).contains("Cancel supplier order #6");
        assertThat(message.link()).isEqualTo("/warehouse/orders");
        assertThat(message.roles()).containsExactlyInAnyOrder("ADMIN", "WAREHOUSE");
    }

    @Test
    void onlyInformsTheWarehouseWhenThereIsNoOpenOrder() {
        StaffMessage message = compose(request("REJECTED", "Inspection completed without this part", null, true));

        assertThat(message.message()).doesNotContain("Cancel");
        assertThat(message.link()).isEqualTo("/warehouse/requests");
    }

    @Test
    void tellsTheMechanicAboutARejectionByTheWarehouse() {
        StaffMessage message = compose(request("REJECTED", "No supplier has this part", null, false));

        assertThat(message.type()).isEqualTo(StaffNotificationType.PART_REQUEST_REJECTED);
        assertThat(message.roles()).isEqualTo(Set.of("ADMIN", "MECHANIC"));
    }

    @Test
    void tellsTheWarehouseThatARequestWasRemoved() {
        StaffMessage message = compose(request("REMOVED", "Removed by mechanic", null, false));

        assertThat(message.type()).isEqualTo(StaffNotificationType.PART_REQUEST_REMOVED);
        assertThat(message.message()).startsWith("Removed by mechanic before it was ordered");
        assertThat(message.roles()).containsExactlyInAnyOrder("ADMIN", "WAREHOUSE");
    }

    @Test
    void notifiesTheAdminOnlyAboutPaidInvoices() {
        assertThat(composer.compose(invoice("UNPAID"), CAR)).isEmpty();
        assertThat(composer.compose(invoice("PAID"), CAR)).get()
                .extracting(StaffMessage::type).isEqualTo(StaffNotificationType.INVOICE_PAID);
    }

    private StaffMessage compose(PartRequestChangedEvent event) {
        return composer.compose(event, CAR).orElseThrow();
    }

    private PartRequestChangedEvent request(String status, String reason, Long order, boolean closedByInspection) {
        return PartRequestChangedEvent.of("c-1", 12L, 2L, status, "Timing chain kit", 1, "90-GT-001", "mechanic",
                reason, order, closedByInspection);
    }

    private InvoiceStatusChangedEvent invoice(String status) {
        return InvoiceStatusChangedEvent.of("c-1", 12L, "INV-000012", status, new BigDecimal("2800.00"),
                BigDecimal.ZERO, "AZN", null, null, false);
    }
}

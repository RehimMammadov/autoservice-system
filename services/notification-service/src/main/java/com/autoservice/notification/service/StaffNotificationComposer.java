package com.autoservice.notification.service;

import com.autoservice.common.event.DomainEvent;
import com.autoservice.common.event.billing.InvoiceStatusChangedEvent;
import com.autoservice.common.event.car.CarArrivedEvent;
import com.autoservice.common.event.parts.PartRequestChangedEvent;
import com.autoservice.common.event.parts.PartsArrivedEvent;
import com.autoservice.common.event.parts.PartsUnavailableEvent;
import com.autoservice.common.event.parts.PricedPartLine;
import com.autoservice.common.event.parts.SupplierOrderDeliveredEvent;
import com.autoservice.common.event.parts.SupplierOrderPlacedEvent;
import com.autoservice.common.event.repair.EstimateApprovedEvent;
import com.autoservice.common.event.repair.EstimateSentEvent;
import com.autoservice.common.event.repair.RepairCompletedEvent;
import com.autoservice.notification.model.StaffNotificationType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class StaffNotificationComposer {

    public static final String ADMIN = "ADMIN";
    public static final String MECHANIC = "MECHANIC";
    public static final String WAREHOUSE = "WAREHOUSE";
    public static final String CASHIER = "CASHIER";

    private static final String REQUESTS = "/warehouse/requests";

    public record StaffMessage(StaffNotificationType type, String title, String message, String link,
                               Set<String> roles) {
    }

    public Optional<StaffMessage> compose(DomainEvent event, String car) {
        return Optional.ofNullable(switch (event) {
            case CarArrivedEvent arrived -> new StaffMessage(StaffNotificationType.NEW_INSPECTION,
                    "New car for inspection: " + car,
                    arrivedText(arrived), inspection(arrived.visitId()), Set.of(MECHANIC));
            case EstimateSentEvent estimate -> new StaffMessage(StaffNotificationType.INSPECTION_COMPLETED,
                    "Estimate for " + car + " is waiting for the client",
                    "Inspection completed: " + estimate.laborHours().stripTrailingZeros().toPlainString()
                            + " h of labor, " + estimate.partLines() + " part line(s). Call the client to approve.",
                    inspection(estimate.visitId()), Set.of(ADMIN));
            case EstimateApprovedEvent decided -> decided.rejectedByClient()
                    ? new StaffMessage(StaffNotificationType.REPAIR_DECLINED, "Client declined the repair of " + car,
                    "The car can be released to the client.", "/reception/visits", Set.of(ADMIN, MECHANIC))
                    : new StaffMessage(StaffNotificationType.WORKS_APPROVED, "Works for " + car + " are approved",
                    decided.approvedFaultIds().size() + " work(s) approved, the repair can start when parts are reserved.",
                    inspection(decided.visitId()), Set.of(ADMIN, MECHANIC));
            case PartsUnavailableEvent unavailable -> unavailable.missingParts().isEmpty() ? null
                    : new StaffMessage(StaffNotificationType.PARTS_MISSING, "Parts missing for " + car,
                    names(unavailable.missingParts()) + ". Ordered from the supplier automatically.",
                    "/warehouse/orders", Set.of(ADMIN, WAREHOUSE, MECHANIC));
            case PartsArrivedEvent arrived -> !arrived.fullyReserved() ? null
                    : new StaffMessage(StaffNotificationType.PARTS_ARRIVED, "Parts for " + car + " have arrived",
                    "All parts are reserved, the repair can start.", inspection(arrived.visitId()),
                    Set.of(ADMIN, MECHANIC));
            case RepairCompletedEvent ignored -> new StaffMessage(StaffNotificationType.CAR_READY,
                    car + " is ready", "The repair is completed, the invoice is waiting for payment.",
                    "/billing/invoices", Set.of(ADMIN, CASHIER));
            case InvoiceStatusChangedEvent invoice -> !"PAID".equals(invoice.status()) ? null
                    : new StaffMessage(StaffNotificationType.INVOICE_PAID,
                    "Invoice " + invoice.invoiceNumber() + " is paid",
                    car + " can be released to the client.", "/reception/visits", Set.of(ADMIN));
            case SupplierOrderPlacedEvent placed -> new StaffMessage(StaffNotificationType.SUPPLIER_ORDER_PLACED,
                    "Supplier order #" + placed.orderId() + " placed automatically",
                    placed.partName() + " x" + placed.quantity() + " from " + placed.supplierName() + " ("
                            + reason(placed.reason()) + ").",
                    "/warehouse/orders", Set.of(ADMIN, WAREHOUSE));
            case SupplierOrderDeliveredEvent delivered -> new StaffMessage(
                    StaffNotificationType.SUPPLIER_ORDER_DELIVERED,
                    "Supplier order #" + delivered.orderId() + " delivered",
                    delivered.partName() + " x" + delivered.quantity() + " from " + delivered.supplierName()
                            + ". In stock: " + delivered.stockQuantity() + ", available: "
                            + delivered.availableQuantity() + ".",
                    "/warehouse/parts", Set.of(ADMIN, WAREHOUSE));
            case PartRequestChangedEvent request -> partRequest(request, car);
            default -> null;
        });
    }

    private StaffMessage partRequest(PartRequestChangedEvent event, String car) {
        String part = event.partName() + " x" + event.quantity();
        String number = "Part request #" + event.requestId();
        return switch (event.status()) {
            case "NEW" -> event.reason() == null
                    ? new StaffMessage(StaffNotificationType.PART_REQUESTED, number + ": " + part,
                    "Requested by " + event.requestedBy() + " for " + car + ".", REQUESTS,
                    Set.of(ADMIN, WAREHOUSE))
                    : new StaffMessage(StaffNotificationType.PART_REQUESTED, number + " is open again: " + part,
                    event.reason() + ". Order the part again.", REQUESTS, Set.of(ADMIN, WAREHOUSE));
            case "ORDERED" -> new StaffMessage(StaffNotificationType.PART_REQUEST_ORDERED,
                    part + " ordered from the supplier", number + " for " + car + " is ordered.",
                    inspection(event.visitId()), Set.of(MECHANIC));
            case "RECEIVED" -> new StaffMessage(StaffNotificationType.PART_REQUEST_RECEIVED,
                    part + " arrived for " + car, number + " from " + event.requestedBy()
                    + " is in stock, issue it to the mechanic.", REQUESTS, Set.of(ADMIN, WAREHOUSE));
            case "ISSUED" -> new StaffMessage(StaffNotificationType.PART_REQUEST_ISSUED,
                    part + " is issued for " + car, number + " is ready, add the part to the fault.",
                    inspection(event.visitId()), Set.of(MECHANIC));
            case "REMOVED" -> new StaffMessage(StaffNotificationType.PART_REQUEST_REMOVED,
                    number + " removed: " + part, event.reason() + " before it was ordered, nothing to do for " + car
                    + ".", REQUESTS, Set.of(ADMIN, WAREHOUSE));
            case "REJECTED" -> event.closedByInspection() ? closedByInspection(event, number, part, car)
                    : new StaffMessage(StaffNotificationType.PART_REQUEST_REJECTED,
                    number + " rejected: " + part, "Reason: " + event.reason() + ".",
                    inspection(event.visitId()), Set.of(ADMIN, MECHANIC));
            default -> null;
        };
    }

    private StaffMessage closedByInspection(PartRequestChangedEvent event, String number, String part, String car) {
        String text = "The inspection of " + car + " was completed without this part.";
        if (event.openSupplierOrderId() == null) {
            return new StaffMessage(StaffNotificationType.PART_REQUEST_CLOSED, number + " closed: " + part, text,
                    REQUESTS, Set.of(ADMIN, WAREHOUSE));
        }
        return new StaffMessage(StaffNotificationType.PART_REQUEST_CLOSED, number + " closed: " + part,
                text + " Cancel supplier order #" + event.openSupplierOrderId() + " if the part is not needed in stock.",
                "/warehouse/orders", Set.of(ADMIN, WAREHOUSE));
    }

    private String arrivedText(CarArrivedEvent event) {
        String works = event.worksOrEmpty().stream()
                .map(CarArrivedEvent.OrderedWork::title)
                .collect(Collectors.joining(", "));
        String complaint = event.complaint() == null || event.complaint().isBlank() ? null : event.complaint().trim();
        if (!works.isEmpty() && complaint != null) {
            return "Service: " + works + ". Complaint: " + complaint;
        }
        return complaint != null ? complaint : "Service: " + works;
    }

    private String inspection(Long visitId) {
        return "/diagnostics/visits/" + visitId;
    }

    private String names(List<PricedPartLine> parts) {
        return parts.stream()
                .map(part -> part.partName() + " x" + part.quantity())
                .collect(Collectors.joining(", "));
    }

    private String reason(String reason) {
        return "CUSTOMER_WAITING".equals(reason) ? "a repair is waiting for it"
                : reason.toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}

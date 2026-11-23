package com.autoservice.reception.controller;

import com.autoservice.reception.dto.request.UpdateMaintenanceRequest;
import com.autoservice.reception.dto.response.CarMaintenanceResponse;
import com.autoservice.reception.dto.response.ReminderRunResponse;
import com.autoservice.reception.maintenance.MaintenanceReminderJob;
import com.autoservice.reception.maintenance.MaintenanceService;
import com.autoservice.reception.pdf.ServiceHistoryPdfService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Maintenance", description = "Maintenance plan of a car, client reminders and service history PDF")
@Validated
@RestController
@RequestMapping("/api/reception")
@RequiredArgsConstructor
public class MaintenanceController {

    private final MaintenanceService maintenanceService;
    private final MaintenanceReminderJob reminderJob;
    private final ServiceHistoryPdfService pdfService;

    @Operation(summary = "Maintenance plan of a car: last done, next due and status of every work; "
            + "mileage is the value typed at reception, the last recorded one when empty")
    @GetMapping("/cars/{plate}/maintenance")
    public CarMaintenanceResponse plan(@PathVariable String plate,
                                       @RequestParam(required = false) @PositiveOrZero @Max(2_000_000) Integer mileage) {
        return maintenanceService.findForCar(plate, mileage);
    }

    @Operation(summary = "Change the oil change interval and the last done mileage of works done outside the service")
    @PutMapping("/cars/{plate}/maintenance")
    public CarMaintenanceResponse update(@PathVariable String plate,
                                         @Valid @RequestBody UpdateMaintenanceRequest request) {
        return maintenanceService.update(plate, request);
    }

    @Operation(summary = "Service history of a car as PDF: maintenance plan, oil service book and visits")
    @GetMapping(value = "/cars/{plate}/history/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> historyPdf(@PathVariable String plate) {
        ServiceHistoryPdfService.Document document = pdfService.render(plate);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(document.filename()).build().toString())
                .body(document.content());
    }

    @Operation(summary = "Run the daily maintenance check now: one email per car with every due work, "
            + "a work is reminded once per status")
    @PostMapping("/maintenance/reminders/run")
    public ReminderRunResponse runReminders() {
        return reminderJob.run();
    }
}

package com.autoservice.billing.controller;

import com.autoservice.billing.dto.request.BonusRequest;
import com.autoservice.billing.dto.request.PaymentRequest;
import com.autoservice.billing.dto.response.BillingDocumentResponse;
import com.autoservice.billing.dto.response.BonusAccountResponse;
import com.autoservice.billing.model.DocumentKind;
import com.autoservice.billing.model.DocumentStatus;
import com.autoservice.billing.pdf.BillingPdfService;
import com.autoservice.billing.service.BillingService;
import com.autoservice.billing.service.BonusService;
import com.autoservice.common.messaging.MessageHeaders;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;

@Tag(name = "Billing", description = "Cost estimates, final invoices, prepayments, payments and PDF documents")
@RestController
@RequestMapping("/api/billing")
@RequiredArgsConstructor
public class BillingController {

    private static final String UNKNOWN_USER = "unknown";

    private final BillingService billingService;
    private final BillingPdfService billingPdfService;
    private final BonusService bonusService;

    @Operation(summary = "Preliminary cost estimate of a visit")
    @GetMapping("/estimates/{visitId}")
    public BillingDocumentResponse findEstimate(@PathVariable Long visitId) {
        return billingService.findByVisit(visitId, DocumentKind.ESTIMATE);
    }

    @Operation(summary = "All estimates, newest first")
    @GetMapping("/estimates")
    public List<BillingDocumentResponse> findEstimates() {
        return billingService.findAll(DocumentKind.ESTIMATE, null, null);
    }

    @Operation(summary = "Prepayment for expensive parts against the estimate of a visit")
    @PostMapping("/estimates/{visitId}/prepay")
    public BillingDocumentResponse prepay(@PathVariable Long visitId, @Valid @RequestBody PaymentRequest request) {
        return billingService.prepay(visitId, request);
    }

    @Operation(summary = "Estimate of a visit as PDF")
    @GetMapping(value = "/estimates/{visitId}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> estimatePdf(@PathVariable Long visitId) {
        return pdf(visitId, DocumentKind.ESTIMATE);
    }

    @Operation(summary = "Final invoice of a visit with payments")
    @GetMapping("/invoices/{visitId}")
    public BillingDocumentResponse findInvoice(@PathVariable Long visitId) {
        return billingService.findByVisit(visitId, DocumentKind.INVOICE);
    }

    @Operation(summary = "Invoices, newest first, optionally filtered by status and client")
    @GetMapping("/invoices")
    public List<BillingDocumentResponse> findInvoices(@RequestParam(required = false) DocumentStatus status,
                                                      @RequestParam(required = false) Long clientId) {
        return billingService.findAll(DocumentKind.INVOICE, status, clientId);
    }

    @Operation(summary = "Pay an invoice fully or partially; invoiceId is the id field of the invoice")
    @PostMapping("/invoices/{invoiceId}/pay")
    public BillingDocumentResponse pay(@PathVariable Long invoiceId, @Valid @RequestBody PaymentRequest request) {
        return billingService.pay(invoiceId, request);
    }

    @Operation(summary = "Cashier spends client bonuses for a discount on an unpaid invoice: 1000 = 5%, 2500 = 10%, "
            + "5000 = 15%")
    @PostMapping("/invoices/{invoiceId}/bonus")
    public BillingDocumentResponse applyBonus(@PathVariable Long invoiceId, @Valid @RequestBody BonusRequest request,
                                              @RequestHeader(name = MessageHeaders.USER_NAME,
                                                      defaultValue = UNKNOWN_USER) String username) {
        return billingService.applyBonus(invoiceId, request.points(), username);
    }

    @Operation(summary = "Remove the bonus discount before the first payment, the bonuses go back to the client")
    @DeleteMapping("/invoices/{invoiceId}/bonus")
    public BillingDocumentResponse removeBonus(@PathVariable Long invoiceId,
                                               @RequestHeader(name = MessageHeaders.USER_NAME,
                                                       defaultValue = UNKNOWN_USER) String username) {
        return billingService.removeBonus(invoiceId, username);
    }

    @Operation(summary = "Bonus balance of a client, discount levels and the latest bonus operations")
    @GetMapping("/bonuses/{clientId}")
    public BonusAccountResponse bonuses(@PathVariable Long clientId) {
        return bonusService.account(clientId);
    }

    @Operation(summary = "Final invoice of a visit as PDF: client, car, engine, works, parts, discount, warranty, payments")
    @GetMapping(value = "/invoices/{visitId}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> invoicePdf(@PathVariable Long visitId) {
        return pdf(visitId, DocumentKind.INVOICE);
    }

    private ResponseEntity<byte[]> pdf(Long visitId, DocumentKind kind) {
        byte[] pdf = billingPdfService.render(visitId, kind);
        String filename = kind.name().toLowerCase(Locale.ROOT) + "-" + visitId + ".pdf";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(filename).build()
                        .toString())
                .body(pdf);
    }
}

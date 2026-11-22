package com.autoservice.billing.service;

import com.autoservice.billing.config.BillingProperties;
import com.autoservice.billing.dto.request.PaymentRequest;
import com.autoservice.billing.entity.BillingDocument;
import com.autoservice.billing.entity.Payment;
import com.autoservice.billing.exception.ConflictException;
import com.autoservice.billing.mapper.BillingMapper;
import com.autoservice.billing.model.DocumentKind;
import com.autoservice.billing.model.DocumentStatus;
import com.autoservice.billing.model.PaymentMethod;
import com.autoservice.billing.repository.BillingDocumentRepository;
import com.autoservice.billing.repository.PaymentRepository;
import com.autoservice.billing.repository.ProcessedCommandRepository;
import com.autoservice.common.event.billing.InvoiceStatusChangedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BillingServiceBonusTest {

    @Mock
    private BillingDocumentRepository documentRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ProcessedCommandRepository processedCommandRepository;

    @Mock
    private BillingMapper billingMapper;

    @Mock
    private BonusService bonusService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private BillingService billingService;

    private BillingDocument invoice;

    @BeforeEach
    void setUp() {
        BillingProperties properties = new BillingProperties(BigDecimal.valueOf(40), "AZN", "Asia/Baku",
                new BillingProperties.Company("AutoService", "Baku", "+994"),
                new BillingProperties.Bonus(List.of(new BillingProperties.Tier(2500, BigDecimal.valueOf(10)))),
                new BillingProperties.Prepayment(BigDecimal.valueOf(300), BigDecimal.valueOf(50)));
        billingService = new BillingService(documentRepository, paymentRepository, processedCommandRepository,
                properties, billingMapper, bonusService, eventPublisher);
        invoice = new BillingDocument();
        invoice.setId(40L);
        invoice.setKind(DocumentKind.INVOICE);
        invoice.setNumber("INV-000014");
        invoice.setVisitId(14L);
        invoice.setStatus(DocumentStatus.UNPAID);
        invoice.setClientId(7L);
        invoice.setClientName("Bonus Client");
        invoice.setSubtotal(new BigDecimal("800.00"));
        invoice.setTotal(new BigDecimal("800.00"));
        invoice.setCurrency("AZN");
        when(documentRepository.findForUpdateById(40L)).thenReturn(Optional.of(invoice));
    }

    @Test
    void appliesTheBonusDiscountToTheWholeInvoice() {
        when(paymentRepository.findByDocumentIdOrderByPaidAtAsc(40L)).thenReturn(List.of());
        when(bonusService.tier(2500)).thenReturn(new BillingProperties.Tier(2500, BigDecimal.valueOf(10)));
        when(bonusService.spend(invoice, 2500, "cashier")).thenReturn(300);

        billingService.applyBonus(40L, 2500, "cashier");

        assertThat(invoice.getBonusPointsSpent()).isEqualTo(2500);
        assertThat(invoice.getDiscountAmount()).isEqualByComparingTo("80.00");
        assertThat(invoice.getTotal()).isEqualByComparingTo("720.00");
        assertThat(invoice.getAmountDue()).isEqualByComparingTo("720.00");
        assertThat(publishedEvent().discountChanged()).isTrue();
    }

    @Test
    void marksTheInvoicePaidWhenThePrepaymentCoversTheDiscountedTotal() {
        invoice.setPrepaidAmount(new BigDecimal("750.00"));
        invoice.setPaidAmount(new BigDecimal("750.00"));
        invoice.setStatus(DocumentStatus.PARTIALLY_PAID);
        when(paymentRepository.findByDocumentIdOrderByPaidAtAsc(40L)).thenReturn(List.of());
        when(bonusService.tier(2500)).thenReturn(new BillingProperties.Tier(2500, BigDecimal.valueOf(10)));
        when(bonusService.earn(invoice)).thenReturn(720);

        billingService.applyBonus(40L, 2500, "cashier");

        assertThat(invoice.getStatus()).isEqualTo(DocumentStatus.PAID);
        assertThat(invoice.getPaidAmount()).isEqualByComparingTo("720.00");
        assertThat(invoice.getRefundDue()).isEqualByComparingTo("30.00");
        assertThat(invoice.getBonusPointsEarned()).isEqualTo(720);
    }

    @Test
    void returnsTheBonusesWhenTheDiscountIsRemoved() {
        invoice.setBonusPointsSpent(2500);
        invoice.setDiscountPercent(BigDecimal.valueOf(10));
        invoice.setDiscountAmount(new BigDecimal("80.00"));
        invoice.setTotal(new BigDecimal("720.00"));
        when(paymentRepository.findByDocumentIdOrderByPaidAtAsc(40L)).thenReturn(List.of());
        when(bonusService.giveBack(invoice, 2500, "cashier")).thenReturn(2800);

        billingService.removeBonus(40L, "cashier");

        assertThat(invoice.getBonusPointsSpent()).isZero();
        assertThat(invoice.getTotal()).isEqualByComparingTo("800.00");
        assertThat(invoice.getDiscountAmount()).isEqualByComparingTo("0.00");
    }

    @Test
    void doesNotChangeBonusesAfterTheFirstPayment() {
        when(paymentRepository.findByDocumentIdOrderByPaidAtAsc(40L)).thenReturn(List.of(new Payment()));

        assertThatThrownBy(() -> billingService.applyBonus(40L, 2500, "cashier"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already has payments");
        verify(bonusService, never()).spend(any(), anyInt(), anyString());
    }

    @Test
    void doesNotApplyASecondDiscount() {
        invoice.setBonusPointsSpent(1000);
        when(paymentRepository.findByDocumentIdOrderByPaidAtAsc(40L)).thenReturn(List.of());

        assertThatThrownBy(() -> billingService.applyBonus(40L, 2500, "cashier"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("remove it first");
    }

    @Test
    void earnsBonusesOnceWhenTheInvoiceIsPaidInFull() {
        when(bonusService.earn(invoice)).thenReturn(800);
        when(bonusService.balance(7L)).thenReturn(800);

        billingService.pay(40L, new PaymentRequest(new BigDecimal("800.00"), PaymentMethod.CARD));

        assertThat(invoice.getStatus()).isEqualTo(DocumentStatus.PAID);
        assertThat(invoice.getBonusPointsEarned()).isEqualTo(800);
        InvoiceStatusChangedEvent event = publishedEvent();
        assertThat(event.bonusEarned()).isEqualTo(800);
        assertThat(event.bonusBalance()).isEqualTo(800);
        assertThat(event.discountChanged()).isFalse();
    }

    private InvoiceStatusChangedEvent publishedEvent() {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(captor.capture());
        return (InvoiceStatusChangedEvent) captor.getValue();
    }
}

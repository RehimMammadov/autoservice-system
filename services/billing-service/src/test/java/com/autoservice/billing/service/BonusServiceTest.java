package com.autoservice.billing.service;

import com.autoservice.billing.config.BillingProperties;
import com.autoservice.billing.dto.response.BonusAccountResponse;
import com.autoservice.billing.entity.BillingDocument;
import com.autoservice.billing.entity.BonusAccount;
import com.autoservice.billing.entity.BonusTransaction;
import com.autoservice.billing.exception.BusinessRuleException;
import com.autoservice.billing.model.BonusOperation;
import com.autoservice.billing.repository.BonusAccountRepository;
import com.autoservice.billing.repository.BonusTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BonusServiceTest {

    @Mock
    private BonusAccountRepository accountRepository;

    @Mock
    private BonusTransactionRepository transactionRepository;

    private BonusService bonusService;

    @BeforeEach
    void setUp() {
        BillingProperties properties = new BillingProperties(BigDecimal.valueOf(40), "AZN", "Asia/Baku",
                new BillingProperties.Company("AutoService", "Baku", "+994"),
                new BillingProperties.Bonus(List.of(
                        new BillingProperties.Tier(5000, BigDecimal.valueOf(15)),
                        new BillingProperties.Tier(1000, BigDecimal.valueOf(5)),
                        new BillingProperties.Tier(2500, BigDecimal.valueOf(10)))),
                new BillingProperties.Prepayment(BigDecimal.valueOf(300), BigDecimal.valueOf(50)));
        bonusService = new BonusService(accountRepository, transactionRepository, properties);
    }

    @Test
    void earnsOneBonusForEveryWholeManatOfTheTotal() {
        BonusAccount account = account(200);
        when(accountRepository.findForUpdate(7L)).thenReturn(Optional.of(account));

        int earned = bonusService.earn(invoice("756.99"));

        assertThat(earned).isEqualTo(756);
        assertThat(account.getBalance()).isEqualTo(956);
        assertThat(account.getEarnedTotal()).isEqualTo(756);
        BonusTransaction transaction = savedTransaction();
        assertThat(transaction.getOperation()).isEqualTo(BonusOperation.EARNED);
        assertThat(transaction.getBalanceAfter()).isEqualTo(956);
        assertThat(transaction.getCreatedBy()).isEqualTo(BonusService.SYSTEM_USER);
    }

    @Test
    void earnsNothingForAFreeWarrantyInvoice() {
        assertThat(bonusService.earn(invoice("0.00"))).isZero();

        verify(accountRepository, never()).findForUpdate(any());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void spendsBonusesAndKeepsTheRestOnTheBalance() {
        BonusAccount account = account(1200);
        when(accountRepository.findForUpdate(7L)).thenReturn(Optional.of(account));

        int balance = bonusService.spend(invoice("800.00"), 1000, "cashier");

        assertThat(balance).isEqualTo(200);
        assertThat(account.getSpentTotal()).isEqualTo(1000);
        assertThat(savedTransaction().getOperation()).isEqualTo(BonusOperation.SPENT);
    }

    @Test
    void refusesToSpendMoreThanTheBalance() {
        when(accountRepository.findForUpdate(7L)).thenReturn(Optional.of(account(999)));

        assertThatThrownBy(() -> bonusService.spend(invoice("800.00"), 1000, "cashier"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("has 999 bonuses, 1000 are needed");
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void givesTheBonusesBackWhenTheDiscountIsRemoved() {
        BonusAccount account = account(300);
        account.setSpentTotal(2500);
        when(accountRepository.findForUpdate(7L)).thenReturn(Optional.of(account));

        assertThat(bonusService.giveBack(invoice("720.00"), 2500, "cashier")).isEqualTo(2800);
        assertThat(account.getSpentTotal()).isZero();
        assertThat(savedTransaction().getOperation()).isEqualTo(BonusOperation.RETURNED);
    }

    @Test
    void acceptsOnlyTheConfiguredDiscountLevels() {
        assertThat(bonusService.tier(2500).percent()).isEqualByComparingTo("10");
        assertThatThrownBy(() -> bonusService.tier(1500))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("1500 bonuses is not a discount level");
    }

    @Test
    void showsTheLevelsAvailableForTheBalanceInAscendingOrder() {
        when(accountRepository.findById(7L)).thenReturn(Optional.of(account(2600)));
        when(transactionRepository.findTop50ByClientIdOrderByCreatedAtDescIdDesc(7L)).thenReturn(List.of());

        BonusAccountResponse response = bonusService.account(7L);

        assertThat(response.tiers()).extracting(BonusAccountResponse.Tier::points).containsExactly(1000, 2500, 5000);
        assertThat(response.tiers()).extracting(BonusAccountResponse.Tier::available)
                .containsExactly(true, true, false);
    }

    private BonusAccount account(int balance) {
        BonusAccount account = new BonusAccount(7L);
        account.setBalance(balance);
        return account;
    }

    private BillingDocument invoice(String total) {
        BillingDocument invoice = new BillingDocument();
        invoice.setId(40L);
        invoice.setNumber("INV-000014");
        invoice.setClientId(7L);
        invoice.setClientName("Bonus Client");
        invoice.setTotal(new BigDecimal(total));
        return invoice;
    }

    private BonusTransaction savedTransaction() {
        ArgumentCaptor<BonusTransaction> captor = ArgumentCaptor.forClass(BonusTransaction.class);
        verify(transactionRepository).save(captor.capture());
        return captor.getValue();
    }
}

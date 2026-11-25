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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.util.Comparator;

@Slf4j
@Service
@RequiredArgsConstructor
public class BonusService {

    public static final String SYSTEM_USER = "system";

    private final BonusAccountRepository accountRepository;
    private final BonusTransactionRepository transactionRepository;
    private final BillingProperties properties;

    @Transactional(readOnly = true)
    public BonusAccountResponse account(Long clientId) {
        BonusAccount account = accountRepository.findById(clientId).orElseGet(() -> new BonusAccount(clientId));
        return new BonusAccountResponse(clientId, account.getBalance(), account.getEarnedTotal(),
                account.getSpentTotal(),
                properties.bonus().tiers().stream()
                        .sorted(Comparator.comparingInt(BillingProperties.Tier::points))
                        .map(tier -> new BonusAccountResponse.Tier(tier.points(), tier.percent(),
                                account.getBalance() >= tier.points()))
                        .toList(),
                transactionRepository.findTop50ByClientIdOrderByCreatedAtDescIdDesc(clientId).stream()
                        .map(transaction -> new BonusAccountResponse.Transaction(transaction.getId(),
                                transaction.getOperation(), transaction.getPoints(), transaction.getBalanceAfter(),
                                transaction.getDocumentId(), transaction.getNote(), transaction.getCreatedBy(),
                                transaction.getCreatedAt()))
                        .toList());
    }

    @Transactional(readOnly = true)
    public Integer balance(Long clientId) {
        return clientId == null ? null
                : accountRepository.findById(clientId).map(BonusAccount::getBalance).orElse(0);
    }

    public BillingProperties.Tier tier(int points) {
        return properties.bonus().tier(points).orElseThrow(() -> new BusinessRuleException(points
                + " bonuses is not a discount level, choose one of " + properties.bonus().tiers().stream()
                .map(tier -> tier.points() + " (" + tier.percent().stripTrailingZeros().toPlainString() + "%)")
                .toList()));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public int spend(BillingDocument invoice, int points, String username) {
        BonusAccount account = lockedAccount(invoice.getClientId());
        if (account.getBalance() < points) {
            throw new BusinessRuleException(invoice.getClientName() + " has " + account.getBalance()
                    + " bonuses, " + points + " are needed for this discount");
        }
        account.setBalance(account.getBalance() - points);
        account.setSpentTotal(account.getSpentTotal() + points);
        record(account, invoice, BonusOperation.SPENT, points, "Discount on invoice " + invoice.getNumber(), username);
        return account.getBalance();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public int giveBack(BillingDocument invoice, int points, String username) {
        BonusAccount account = lockedAccount(invoice.getClientId());
        account.setBalance(account.getBalance() + points);
        account.setSpentTotal(Math.max(0, account.getSpentTotal() - points));
        record(account, invoice, BonusOperation.RETURNED, points, "Discount removed from invoice "
                + invoice.getNumber(), username);
        return account.getBalance();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public int earn(BillingDocument invoice) {
        int points = invoice.getTotal().setScale(0, RoundingMode.DOWN).intValueExact();
        if (invoice.getClientId() == null || points <= 0) {
            return 0;
        }
        BonusAccount account = lockedAccount(invoice.getClientId());
        account.setBalance(account.getBalance() + points);
        account.setEarnedTotal(account.getEarnedTotal() + points);
        record(account, invoice, BonusOperation.EARNED, points, "Invoice " + invoice.getNumber() + " paid",
                SYSTEM_USER);
        return points;
    }

    private BonusAccount lockedAccount(Long clientId) {
        return accountRepository.findForUpdate(clientId)
                .orElseGet(() -> accountRepository.saveAndFlush(new BonusAccount(clientId)));
    }

    private void record(BonusAccount account, BillingDocument invoice, BonusOperation operation, int points,
                        String note, String username) {
        BonusTransaction transaction = new BonusTransaction();
        transaction.setClientId(account.getClientId());
        transaction.setDocumentId(invoice.getId());
        transaction.setOperation(operation);
        transaction.setPoints(points);
        transaction.setBalanceAfter(account.getBalance());
        transaction.setNote(note);
        transaction.setCreatedBy(username);
        transactionRepository.save(transaction);
        log.info("Bonuses {} {} for client {} ({}), invoice {}: balance {}", operation, points,
                account.getClientId(), invoice.getClientName(), invoice.getNumber(), account.getBalance());
    }
}

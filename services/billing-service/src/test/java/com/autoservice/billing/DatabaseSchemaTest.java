package com.autoservice.billing;

import com.autoservice.billing.entity.BonusAccount;
import com.autoservice.billing.repository.BonusAccountRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
class DatabaseSchemaTest {

    private static final String EARNED = "INSERT INTO bonus_transactions "
            + "(client_id, document_id, operation, points, balance_after, created_by) "
            + "VALUES (?, ?, 'EARNED', ?, ?, 'test')";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private Flyway flyway;

    @Autowired
    private BonusAccountRepository accountRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void appliesEveryMigrationAndMatchesTheEntities() {
        assertThat(flyway.info().applied()).isNotEmpty();
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    void marksEveryPaidInvoiceAsSettledForBonuses() {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM billing_documents "
                + "WHERE kind = 'INVOICE' AND status = 'PAID' AND bonus_points_earned IS NULL", Long.class))
                .isZero();
    }

    @Test
    void earnsBonusesOnlyOncePerInvoice() {
        Long invoiceId = jdbc.queryForObject("SELECT id FROM billing_documents WHERE kind = 'INVOICE' "
                + "ORDER BY id LIMIT 1", Long.class);

        jdbc.update(EARNED, 900L, invoiceId, 150, 150);

        assertThatThrownBy(() -> jdbc.update(EARNED, 900L, invoiceId, 150, 300))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void neverLetsTheBalanceGoBelowZero() {
        BonusAccount account = new BonusAccount(901L);
        account.setBalance(100);
        accountRepository.saveAndFlush(account);

        assertThat(accountRepository.findForUpdate(901L)).get().extracting(BonusAccount::getBalance).isEqualTo(100);
        assertThatThrownBy(() -> jdbc.update("UPDATE bonus_accounts SET balance = -1 WHERE client_id = 901"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}

package com.autoservice.reception;

import com.autoservice.reception.entity.ServiceWork;
import com.autoservice.reception.repository.ServiceWorkRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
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

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private Flyway flyway;

    @Autowired
    private ServiceWorkRepository serviceWorkRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void appliesEveryMigrationAndMatchesTheEntities() {
        assertThat(flyway.info().applied()).isNotEmpty();
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    void seedsTheServiceWorksCatalogUsedByTheMaintenancePlan() {
        assertThat(serviceWorkRepository.findByActiveTrueOrderBySortOrderAsc())
                .extracting(ServiceWork::getCode)
                .contains("OIL_CHANGE", "AIR_FILTER", "CABIN_FILTER", "BRAKE_FLUID_CHANGE");
    }

    @Test
    void acceptsOnlyTheAgreedOilIntervals() {
        Long carId = jdbc.queryForObject("SELECT id FROM cars ORDER BY id LIMIT 1", Long.class);

        jdbc.update("UPDATE cars SET oil_interval_km = 7500 WHERE id = ?", carId);

        assertThat(jdbc.queryForObject("SELECT oil_interval_km FROM cars WHERE id = ?", Integer.class, carId))
                .isEqualTo(7500);
        assertThatThrownBy(() -> jdbc.update("UPDATE cars SET oil_interval_km = 8000 WHERE id = ?", carId))
                .hasMessageContaining("oil_interval_km");
    }
}

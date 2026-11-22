package com.autoservice.parts;

import com.autoservice.parts.entity.PartRequest;
import com.autoservice.parts.model.PartRequestStatus;
import com.autoservice.parts.repository.PartRequestRepository;
import com.autoservice.parts.repository.SparePartRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;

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
    private SparePartRepository sparePartRepository;

    @Autowired
    private PartRequestRepository requestRepository;

    @Test
    void appliesEveryMigrationAndMatchesTheEntities() {
        assertThat(flyway.info().applied()).isNotEmpty();
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    void seedsTheSparePartsCatalog() {
        assertThat(sparePartRepository.findByPartNumber("ALT-HY-001")).isPresent();
    }

    @Test
    void findsOnlyTheOpenRequestsOfAVisit() {
        requestRepository.save(request(77L, "Timing chain kit", PartRequestStatus.NEW));
        requestRepository.save(request(77L, "Chain tensioner", PartRequestStatus.REJECTED));
        requestRepository.save(request(78L, "Spark plug", PartRequestStatus.NEW));
        requestRepository.flush();

        assertThat(requestRepository.findByVisitIdAndStatusIn(77L,
                EnumSet.of(PartRequestStatus.NEW, PartRequestStatus.ORDERED, PartRequestStatus.RECEIVED)))
                .extracting(PartRequest::getPartName)
                .containsExactly("Timing chain kit");
    }

    private PartRequest request(Long visitId, String name, PartRequestStatus status) {
        PartRequest request = new PartRequest();
        request.setVisitId(visitId);
        request.setPartName(name);
        request.setQuantity(1);
        request.setRequestedBy("mechanic");
        request.setStatus(status);
        return request;
    }
}

package com.autoservice.billing.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "processed_commands")
@Getter
@NoArgsConstructor
public class ProcessedCommand {

    @Id
    @Column(name = "command_id")
    private UUID commandId;

    @Column(name = "command_type", nullable = false, length = 100)
    private String commandType;

    @Column(name = "visit_id", nullable = false)
    private Long visitId;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    public ProcessedCommand(UUID commandId, String commandType, Long visitId) {
        this.commandId = commandId;
        this.commandType = commandType;
        this.visitId = visitId;
        this.processedAt = Instant.now();
    }
}

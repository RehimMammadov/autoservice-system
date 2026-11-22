package com.autoservice.billing.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "bonus_accounts")
@Getter
@Setter
@NoArgsConstructor
public class BonusAccount {

    @Id
    @Column(name = "client_id")
    private Long clientId;

    @Column(nullable = false)
    private int balance;

    @Column(name = "earned_total", nullable = false)
    private int earnedTotal;

    @Column(name = "spent_total", nullable = false)
    private int spentTotal;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public BonusAccount(Long clientId) {
        this.clientId = clientId;
    }

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }
}

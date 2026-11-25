package com.autoservice.billing.dto.response;

import com.autoservice.billing.model.BonusOperation;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record BonusAccountResponse(
        Long clientId,
        int balance,
        int earnedTotal,
        int spentTotal,
        List<Tier> tiers,
        List<Transaction> transactions
) {

    public record Tier(int points, BigDecimal percent, boolean available) {
    }

    public record Transaction(Long id, BonusOperation operation, int points, int balanceAfter, Long documentId,
                              String note, String createdBy, Instant createdAt) {
    }
}

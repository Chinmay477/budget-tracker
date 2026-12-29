package dev.budget.api.balance.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AccountBalance(UUID accountId, BigDecimal bankBalance, Instant balanceEnteredAt, BigDecimal cardDue,
                             BigDecimal leftAfterCards, List<CardBalance> cards) {
}

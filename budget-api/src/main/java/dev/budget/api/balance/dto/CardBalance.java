package dev.budget.api.balance.dto;

import dev.budget.api.card.enums.CardType;

import java.math.BigDecimal;
import java.util.UUID;

public record CardBalance(UUID cardId, CardType cardType, BigDecimal due, BigDecimal spentThisMonth,
                          LastSpend lastSpend) {
}

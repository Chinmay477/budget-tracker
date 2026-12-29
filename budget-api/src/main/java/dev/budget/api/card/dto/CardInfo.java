package dev.budget.api.card.dto;

import dev.budget.api.card.enums.CardType;

import java.util.UUID;

public record CardInfo(UUID id,
                       CardType cardType,
                       String cardName,
                       String last4) {
}

package dev.budget.api.card.dto;

import dev.budget.api.card.entity.Card;
import dev.budget.api.card.enums.CardType;

import java.util.UUID;

public record CardResponse(UUID id, UUID accountId, CardType cardType, String cardName, String last4, boolean active) {

    public static CardResponse from(Card card) {
        return new CardResponse(card.getId(), card.getAccountId(), card.getType(), card.getName(), card.getLast4(), card.isActive());
    }

}

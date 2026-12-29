package dev.budget.api.transaction.dto;

import dev.budget.api.card.entity.Card;
import dev.budget.api.transaction.entity.Transaction;

public record TransactionWithCard(Transaction transaction, Card card) {
}

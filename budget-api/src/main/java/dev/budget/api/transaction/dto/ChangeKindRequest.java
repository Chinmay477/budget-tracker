package dev.budget.api.transaction.dto;

import dev.budget.api.transaction.enums.TransactionType;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ChangeKindRequest(@NotNull TransactionType kind, UUID cardId) {
}

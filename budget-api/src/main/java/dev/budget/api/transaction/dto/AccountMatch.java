package dev.budget.api.transaction.dto;

import java.util.UUID;

public record AccountMatch(UUID accountId,
                           UUID cardId) {
}

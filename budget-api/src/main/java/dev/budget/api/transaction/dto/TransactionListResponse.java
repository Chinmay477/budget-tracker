package dev.budget.api.transaction.dto;

import java.util.List;

public record TransactionListResponse(List<TransactionResponse> items, boolean hasNext) {
}

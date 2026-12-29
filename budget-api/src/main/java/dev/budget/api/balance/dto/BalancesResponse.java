package dev.budget.api.balance.dto;

import java.math.BigDecimal;
import java.util.List;

public record BalancesResponse(BigDecimal bankBalance, BigDecimal cardDue, BigDecimal leftAfterCards,
                               List<AccountBalance> accounts) {
}

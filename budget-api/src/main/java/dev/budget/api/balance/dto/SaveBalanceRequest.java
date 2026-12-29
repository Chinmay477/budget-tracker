package dev.budget.api.balance.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.util.List;

public record SaveBalanceRequest(
        @PositiveOrZero @Digits(integer = 10, fraction = 2, message = "must have at most 10 digits and 2 decimals") BigDecimal bankBalance,
        List<@NotNull @Valid CardDueRequest> cards) {

    public SaveBalanceRequest {
        cards = cards == null ? List.of() : cards;
    }
}

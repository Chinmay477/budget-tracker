package dev.budget.api.balance.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record CardDueRequest(
        @NotNull UUID cardId,
        @NotNull @Digits(integer = 10, fraction = 2, message = "must have at most 10 digits and 2 decimals") BigDecimal due) {
}

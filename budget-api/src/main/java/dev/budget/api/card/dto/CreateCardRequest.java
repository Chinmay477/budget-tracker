package dev.budget.api.card.dto;

import dev.budget.api.card.enums.CardType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateCardRequest(
        @NotNull CardType cardType,
        @NotBlank @Size(max = 50) String cardName,
        @NotNull @Pattern(regexp = "\\d{4}", message = "must be 4 digits") String last4) {
}

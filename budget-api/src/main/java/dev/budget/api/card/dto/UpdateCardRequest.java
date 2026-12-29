package dev.budget.api.card.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateCardRequest(
        @NotBlank @Size(max = 50) String cardName,
        @NotNull @Pattern(regexp = "\\d{4}", message = "must be 4 digits") String last4,
        @NotNull Boolean active) {
}

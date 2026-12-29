package dev.budget.api.transaction.dto;

import dev.budget.api.transaction.enums.TransactionType;
import dev.budget.parser.dto.enums.PaymentMode;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CreateTransactionRequest(@NotNull TransactionType kind,
                                       @NotNull @Positive
                                       @Digits(integer = 10, fraction = 2, message = "must have at most 10 digits and 2 decimals") BigDecimal amount,
                                       @NotNull Instant txnTime,
                                       @NotBlank @Size(max = 255) String counterparty,
                                       UUID cardId,
                                       @NotNull PaymentMode paymentMode,
                                       @Size(max = 500) String note) {
}

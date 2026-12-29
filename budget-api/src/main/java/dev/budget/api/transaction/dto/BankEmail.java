package dev.budget.api.transaction.dto;

import java.time.Instant;

public record BankEmail(String messageId,
                        String sender,
                        String subject,
                        Instant receivedAt,
                        String html) {
}

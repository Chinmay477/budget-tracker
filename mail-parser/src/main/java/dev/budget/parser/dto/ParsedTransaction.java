package dev.budget.parser.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

public record ParsedTransaction(
        Source source,
        String last4,
        BigDecimal amount,
        String counterparty,
        String vpa,       // null for cards
        LocalDate date,
        LocalTime time,   // null for UPI
        String refNo) {   // null for cards
}

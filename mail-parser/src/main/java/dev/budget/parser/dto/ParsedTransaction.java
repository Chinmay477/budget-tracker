package dev.budget.parser.dto;

import dev.budget.parser.dto.enums.EntryType;
import dev.budget.parser.dto.enums.PaymentMode;
import dev.budget.parser.dto.enums.Source;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Represents a parsed transaction extracted from an email.
 */
public record ParsedTransaction(
        Source source,
        EntryType entryType,
        PaymentMode paymentMode,
        String last4,
        BigDecimal amount,
        String counterparty,
        String vpa,       // null for cards
        LocalDate date,
        LocalTime time,   // null for UPI
        String refNo) {   // null for cards
}

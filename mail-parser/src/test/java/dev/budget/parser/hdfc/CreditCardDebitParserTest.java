package dev.budget.parser.hdfc;

import dev.budget.parser.dto.enums.EntryType;
import dev.budget.parser.dto.ParsedTransaction;
import dev.budget.parser.dto.enums.PaymentMode;
import dev.budget.parser.dto.enums.Source;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

public class CreditCardDebitParserTest {

    private final CreditCardDebitParser parser = new CreditCardDebitParser();

    @Test
    void readsRealEmail() throws IOException {
        assertThat(parser.parse(Emails.text("credit-card-debit.html"))).contains(new ParsedTransaction(
                Source.CREDIT_CARD, EntryType.DEBIT, PaymentMode.CARD, "5678", new BigDecimal("228.17"),
                "ZOMATO", null,
                LocalDate.of(2026, 12, 24), LocalTime.of(1, 29, 47), null));
    }

    @Test
    void ignoresOtherEmails() throws IOException {
        assertThat(parser.parse("Your statement is ready")).isEmpty();
        assertThat(parser.parse(Emails.text("upi-debit.html"))).isEmpty();
    }
}

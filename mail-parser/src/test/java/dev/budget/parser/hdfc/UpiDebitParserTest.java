package dev.budget.parser.hdfc;

import dev.budget.parser.dto.enums.EntryType;
import dev.budget.parser.dto.ParsedTransaction;
import dev.budget.parser.dto.enums.PaymentMode;
import dev.budget.parser.dto.enums.Source;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

public class UpiDebitParserTest {

    private final UpiDebitParser parser = new UpiDebitParser();

    @Test
    void readsRealEmail() throws IOException {
        assertThat(parser.parse(Emails.text("upi-debit.html"))).contains(new ParsedTransaction(
                Source.ACCOUNT, EntryType.DEBIT, PaymentMode.UPI, "1234", new BigDecimal("1.00"),
                "TEST PERSON", "test.person@okbank",
                LocalDate.of(2026, 12, 24), null, "100000000001"));
    }

    @Test
    void readsAmountWithComma() {
        String text = "Dear Customer, Rs.1,290.00 is debited from your account ending 1234 "
                + "towards VPA shop.test@okbank (TEST SHOP PRIVATE LIMITED) on 23-09-26. "
                + "UPI transaction reference no.: 100000000001. Regards";

        assertThat(parser.parse(text)).contains(new ParsedTransaction(
                Source.ACCOUNT, EntryType.DEBIT, PaymentMode.UPI, "1234", new BigDecimal("1290.00"),
                "TEST SHOP PRIVATE LIMITED", "shop.test@okbank",
                LocalDate.of(2026, 9, 23), null, "100000000001"));
    }

    @Test
    void ignoresOtherEmails() throws IOException {
        assertThat(parser.parse("Your statement is ready")).isEmpty();
        assertThat(parser.parse(Emails.text("credit-card-debit.html"))).isEmpty();
    }
}

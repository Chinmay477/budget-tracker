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

public class UpiCreditParserTest {

    private final UpiCreditParser parser = new UpiCreditParser();

    @Test
    void readsRealEmail() throws IOException {
        assertThat(parser.parse(Emails.text("upi-credit.html"))).contains(new ParsedTransaction(
                Source.ACCOUNT, EntryType.CREDIT, PaymentMode.UPI, "1234", new BigDecimal("1.00"),
                "TEST PERSON", "test.person@okbank",
                LocalDate.of(2026, 12, 25), null, "100000000002"));
    }

    @Test
    void readsUpiCredit() {
        String text = "Dear Customer, Rs.1,253.64 has been successfully credited to your HDFC Bank account ending in 1234. "
                + "Date: 22-09-26 Sender: TEST PERSON (VPA: test.person@okbank) "
                + "UPI Reference No.: 100000000002 Regards";

        assertThat(parser.parse(text)).contains(new ParsedTransaction(
                Source.ACCOUNT, EntryType.CREDIT, PaymentMode.UPI, "1234", new BigDecimal("1253.64"),
                "TEST PERSON", "test.person@okbank",
                LocalDate.of(2026, 9, 22), null, "100000000002"));
    }

    @Test
    void ignoresOtherEmails() throws IOException {
        assertThat(parser.parse(Emails.text("upi-debit.html"))).isEmpty();
        assertThat(parser.parse(Emails.text("credit-card-debit.html"))).isEmpty();
    }
}

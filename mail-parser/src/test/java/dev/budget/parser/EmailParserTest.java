package dev.budget.parser;

import dev.budget.parser.dto.enums.EntryType;
import dev.budget.parser.dto.ParsedTransaction;
import dev.budget.parser.dto.enums.Source;
import dev.budget.parser.hdfc.Emails;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

public class EmailParserTest {

    private final EmailParser parser = new EmailParser();

    @Test
    void readsUpiDebit() throws IOException {
        assertThat(parser.parseHtml(Emails.html("upi-debit.html")))
                .map(ParsedTransaction::source).contains(Source.ACCOUNT);
    }

    @Test
    void readsCreditCardDebit() throws IOException {
        assertThat(parser.parseHtml(Emails.html("credit-card-debit.html")))
                .map(ParsedTransaction::source).contains(Source.CREDIT_CARD);
    }

    @Test
    void readsUpiCredit() {
        String html = "<p>Rs.200.00 has been successfully credited to your HDFC Bank account ending in 1234.</p>"
                + "<p>Date: 22-09-26</p><p>Sender: TEST PERSON (VPA: test.person@okbank)</p>"
                + "<p>UPI Reference No.: 100000000002</p>";

        assertThat(parser.parseHtml(html))
                .map(ParsedTransaction::entryType).contains(EntryType.CREDIT);
    }

    @Test
    void readsDebitCardDebit() {
        String html = "<p>Rs.336.00 is debited from your HDFC Bank Debit Card ending <b>4321</b> "
                + "at SWIGGY IN on 08 Jul, 2026 at 21:13:53.</p>";

        assertThat(parser.parseHtml(html))
                .map(ParsedTransaction::source).contains(Source.DEBIT_CARD);
    }

    @Test
    void returnsEmptyForUnknownEmail() {
        assertThat(parser.parseHtml("<p>Your statement is ready</p>")).isEmpty();
    }
}

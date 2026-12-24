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

public class DebitCardDebitParserTest {

    private final DebitCardDebitParser parser = new DebitCardDebitParser();

    @Test
    void readsDebitCardDebit() {
        String text = "Dear Customer, Rs.336.00 is debited from your HDFC Bank Debit Card ending 4321 "
                + "at SWIGGY IN on 08 Jul, 2026 at 21:13:53. Regards";

        assertThat(parser.parse(text)).contains(new ParsedTransaction(
                Source.DEBIT_CARD, EntryType.DEBIT, PaymentMode.CARD, "4321", new BigDecimal("336.00"),
                "SWIGGY IN", null,
                LocalDate.of(2026, 7, 8), LocalTime.of(21, 13, 53), null));
    }

    @Test
    void ignoresOtherEmails() throws IOException {
        assertThat(parser.parse(Emails.text("upi-debit.html"))).isEmpty();
        assertThat(parser.parse(Emails.text("credit-card-debit.html"))).isEmpty();
    }
}

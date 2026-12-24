package dev.budget.parser.hdfc;

import dev.budget.parser.core.AbstractMessageParser;
import dev.budget.parser.dto.enums.EntryType;
import dev.budget.parser.dto.ParsedTransaction;
import dev.budget.parser.dto.enums.PaymentMode;
import dev.budget.parser.dto.enums.Source;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CreditCardDebitParser extends AbstractMessageParser {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM, yyyy", Locale.ENGLISH);

    // Regex pattern to match credit card debit transaction details in the email text
    private static final Pattern CARD_DEBIT = Pattern.compile(
            "Rs\\.\\s*(?<amount>[\\d,]+\\.\\d{2}) has been debited from your HDFC Bank Credit Card ending (?<last4>\\d{4}) "
                    + "towards (?<name>.+?) on (?<date>\\d{2} [A-Za-z]{3}, \\d{4}) at (?<time>\\d{2}:\\d{2}:\\d{2})");

    /**
     * Converts a regex Matcher to a ParsedTransaction.
     * Only called if the regex matches the text.
     *
     * @param m the Matcher containing the matched groups
     * @return a ParsedTransaction object
     */
    @Override
    protected ParsedTransaction toTransaction(Matcher m) {
        return new ParsedTransaction(
                Source.CREDIT_CARD,
                EntryType.DEBIT,
                PaymentMode.CARD,
                m.group("last4"),
                amount(m),
                m.group("name"),
                null,
                LocalDate.parse(m.group("date"), DATE),
                LocalTime.parse(m.group("time")),
                null);
    }

    /**
     * Provides the regex pattern that recognizes this email.
     *
     * @return the compiled Pattern
     */
    @Override
    protected Pattern pattern() {
        return CARD_DEBIT;
    }
}

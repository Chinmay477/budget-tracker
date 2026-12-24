package dev.budget.parser.hdfc;

import dev.budget.parser.dto.ParsedTransaction;
import dev.budget.parser.dto.Source;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CreditCardDebitParser {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM, yyyy", Locale.ENGLISH);

    // Regex pattern to match credit card debit transaction details in the email text
    private static final Pattern CARD_DEBIT = Pattern.compile(
            "Rs\\.\\s*(?<amount>[\\d,]+\\.\\d{2}) has been debited from your HDFC Bank Credit Card ending (?<last4>\\d{4}) "
                    + "towards (?<name>.+?) on (?<date>\\d{2} [A-Za-z]{3}, \\d{4}) at (?<time>\\d{2}:\\d{2}:\\d{2})");

    /**
     * Parses the given text to extract credit card debit transaction details.
     *
     * @param text the text to parse
     * @return an Optional containing the parsed transaction if found, otherwise empty
     */
    public Optional<ParsedTransaction> parse(String text) {
        Matcher m = CARD_DEBIT.matcher(text);
        if (!m.find()) {
            return Optional.empty();
        }

        return Optional.of(new ParsedTransaction(
                Source.CREDIT_CARD,
                m.group("last4"),
                new BigDecimal(m.group("amount").replace(",", "")),
                m.group("name"),
                null,
                LocalDate.parse(m.group("date"), DATE),
                LocalTime.parse(m.group("time")),
                null));
    }
}

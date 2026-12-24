package dev.budget.parser.hdfc;

import dev.budget.parser.dto.ParsedTransaction;
import dev.budget.parser.dto.Source;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class UpiDebitParser {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd-MM-yy");

    // Regex pattern to match UPI debit transaction details in the email text
    private static final Pattern UPI_DEBIT = Pattern.compile(
            "Rs\\.\\s*(?<amount>[\\d,]+\\.\\d{2}) is debited from your account ending (?<last4>\\d{4}) "
                    + "towards VPA (?<vpa>\\S+) \\((?<name>.+?)\\) on (?<date>\\d{2}-\\d{2}-\\d{2})\\b"
                    + ".*?UPI transaction reference no\\.: (?<ref>\\d+)");

    /**
     * Parses the given text to extract UPI debit transaction details.
     *
     * @param text the text to parse
     * @return an Optional containing the parsed transaction if found, otherwise empty
     */
    public Optional<ParsedTransaction> parse(String text) {

        Matcher m = UPI_DEBIT.matcher(text);
        if (!m.find()) {
            return Optional.empty();
        }

        return Optional.of(new ParsedTransaction(
                Source.ACCOUNT,
                m.group("last4"),
                new BigDecimal(m.group("amount").replace(",", "")),
                m.group("name"),
                m.group("vpa"),
                LocalDate.parse(m.group("date"), DATE),
                null,
                m.group("ref")));
    }
}

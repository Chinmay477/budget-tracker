package dev.budget.parser.hdfc;

import dev.budget.parser.core.AbstractMessageParser;
import dev.budget.parser.dto.enums.EntryType;
import dev.budget.parser.dto.ParsedTransaction;
import dev.budget.parser.dto.enums.PaymentMode;
import dev.budget.parser.dto.enums.Source;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class UpiCreditParser extends AbstractMessageParser {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd-MM-yy");

    // Regex pattern to match UPI credit transaction details in the email text
    private static final Pattern UPI_CREDIT = Pattern.compile(
            "Rs\\.\\s*(?<amount>[\\d,]+\\.\\d{2}) has been successfully credited to your HDFC Bank account ending in (?<last4>\\d{4})\\b"
                    + ".*?Date: (?<date>\\d{2}-\\d{2}-\\d{2})\\b"
                    + ".*?Sender: (?<name>.+?) \\(VPA: (?<vpa>[^\\s)]+)\\)"
                    + ".*?UPI Reference No\\.: (?<ref>\\d+)");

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
                Source.ACCOUNT,
                EntryType.CREDIT,
                PaymentMode.UPI,
                m.group("last4"),
                amount(m),
                m.group("name"),
                m.group("vpa"),
                LocalDate.parse(m.group("date"), DATE),
                null,
                m.group("ref"));
    }

    /**
     * Provides the regex pattern that recognizes this email.
     *
     * @return the compiled Pattern
     */
    @Override
    protected Pattern pattern() {
        return UPI_CREDIT;
    }
}

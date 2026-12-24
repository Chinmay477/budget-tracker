package dev.budget.parser.core;

import dev.budget.parser.dto.ParsedTransaction;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Abstract base class for parsing email messages into transactions.
 * Subclasses should provide a regex pattern and implement the toTransaction method.
 */
public abstract class AbstractMessageParser implements MessageParser {

    /**
     * Parses the given text if it matches this parser's regex.
     *
     * @param text the clean text of the email
     * @return an Optional containing the parsed transaction if found, otherwise empty
     */
    @Override
    public final Optional<ParsedTransaction> parse(String text) {
        Matcher m = pattern().matcher(text);
        if (!m.find()) {
            return Optional.empty();
        }
        return Optional.of(toTransaction(m));
    }

    /**
     * Provides the regex pattern that recognizes this email.
     *
     * @return the compiled Pattern
     */
    protected abstract Pattern pattern();

    /**
     * Converts a regex Matcher to a ParsedTransaction.
     * Only called if the regex matches the text.
     *
     * @param m the Matcher containing the matched groups
     * @return a ParsedTransaction object
     */
    protected abstract ParsedTransaction toTransaction(Matcher m);

    /**
     * Extracts the amount from the regex Matcher.
     *
     * @param m the Matcher containing the matched groups
     * @return a BigDecimal representing the amount
     */
    protected static BigDecimal amount(Matcher m) {
        return new BigDecimal(m.group("amount").replace(",", ""));
    }
}

package dev.budget.parser;

import dev.budget.parser.core.MessageParser;
import dev.budget.parser.dto.ParsedTransaction;
import dev.budget.parser.hdfc.CreditCardDebitParser;
import dev.budget.parser.hdfc.DebitCardDebitParser;
import dev.budget.parser.hdfc.UpiCreditParser;
import dev.budget.parser.hdfc.UpiDebitParser;
import dev.budget.parser.utils.EmailTextUtils;

import java.util.List;
import java.util.Optional;

/**
 * Parses email content to extract transaction details.
 */
public class EmailParser {

    // List of parsers for different transaction types
    private final List<MessageParser> parsers = List.of(
            new UpiDebitParser(),
            new UpiCreditParser(),
            new CreditCardDebitParser(),
            new DebitCardDebitParser());

    /**
     * Parses the given HTML email content to extract transaction details.
     *
     * @param html the HTML content of the email
     * @return an Optional containing the parsed transaction if found, otherwise empty
     */
    public Optional<ParsedTransaction> parseHtml(String html) {
        String text = EmailTextUtils.fromHtml(html);

        for (MessageParser parser : parsers) {
            Optional<ParsedTransaction> transaction = parser.parse(text);
            if (transaction.isPresent()) {
                return transaction;
            }
        }
        return Optional.empty();
    }
}

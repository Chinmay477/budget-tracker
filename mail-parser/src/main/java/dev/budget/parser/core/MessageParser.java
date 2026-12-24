package dev.budget.parser.core;

import dev.budget.parser.dto.ParsedTransaction;

import java.util.Optional;

/**
 * Interface for parsing messages to extract transaction details.
 */
public interface MessageParser {

    Optional<ParsedTransaction> parse(String text);
}

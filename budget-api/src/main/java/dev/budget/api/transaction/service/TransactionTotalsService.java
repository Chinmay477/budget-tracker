package dev.budget.api.transaction.service;

import dev.budget.api.transaction.entity.Transaction;
import dev.budget.api.transaction.enums.TransactionType;
import dev.budget.api.transaction.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Adds up transactions for other features, such as balances.
 */
@Service
@RequiredArgsConstructor
public class TransactionTotalsService {

    private final TransactionRepository transactionRepository;

    // Sums the net change in account transactions after a specified timestamp.
    public BigDecimal accountChange(UUID accountId, Instant after) {
        return transactionRepository.sumAccountChange(accountId, after);
    }

    // Sums the net change in card dues after a specified timestamp.
    public BigDecimal cardDueChange(UUID cardId, Instant after) {
        return transactionRepository.sumCardDueChange(cardId, after);
    }

    // Sums the total spending on a card after a specified timestamp.
    public BigDecimal cardSpending(UUID cardId, Instant from) {
        return transactionRepository.sumCardSpending(cardId, from);
    }

    // Gets the last spending transaction for a card.
    public Optional<Transaction> lastSpend(UUID cardId) {
        return transactionRepository.findFirstByCardIdAndKindOrderByTxnTimeDescIdDesc(cardId, TransactionType.EXPENSE);
    }
}

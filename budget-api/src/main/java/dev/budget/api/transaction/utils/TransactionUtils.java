package dev.budget.api.transaction.utils;

import dev.budget.api.card.entity.Card;
import dev.budget.api.card.enums.CardType;
import dev.budget.api.transaction.entity.Transaction;
import dev.budget.api.transaction.enums.TransactionType;
import dev.budget.parser.dto.ParsedTransaction;
import dev.budget.parser.dto.enums.EntryType;
import dev.budget.parser.dto.enums.Source;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Set;

public final class TransactionUtils {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private TransactionUtils() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }

    /**
     * Determines the default transaction type based on the entry type and source of the parsed transaction.
     *
     * @param txn the parsed transaction
     * @return the default transaction type
     */
    public static TransactionType defaultKind(ParsedTransaction txn) {
        if (txn.entryType() == EntryType.DEBIT) {
            return TransactionType.EXPENSE;
        }
        return txn.source() == Source.CREDIT_CARD ? TransactionType.REFUND : TransactionType.INCOME;
    }


    /**
     * Determines the transaction time based on the parsed transaction and the received time of the email.
     * If the parsed transaction does not have a time, it uses the received time of the email if it is on the same day,
     * otherwise it defaults to midnight.
     *
     * @param txn        the parsed transaction
     * @param receivedAt the time the email was received
     * @return the determined transaction time as an Instant
     */
    public static Instant txnTime(ParsedTransaction txn, Instant receivedAt) {
        LocalTime time = txn.time();
        if (time == null) {
            // UPI emails have only a date, so use the time the email arrived if it came the same day
            LocalDateTime received = LocalDateTime.ofInstant(receivedAt, INDIA);
            time = received.toLocalDate().equals(txn.date()) ? received.toLocalTime() : LocalTime.MIDNIGHT;
        }
        return txn.date().atTime(time).atZone(INDIA).toInstant();
    }


    /**
     * Determines the entry type (CREDIT or DEBIT) based on the transaction type.
     *
     * @param kind the transaction type
     * @return the corresponding entry type
     */
    public static EntryType entryType(TransactionType kind) {
        return kind == TransactionType.INCOME || kind == TransactionType.REFUND ? EntryType.CREDIT : EntryType.DEBIT;
    }


    /**
     * Determines if the transaction is on a credit card based on the transaction type and card type.
     *
     * @param kind the transaction type
     * @param card the card associated with the transaction
     * @return true if the transaction is on a credit card, false otherwise
     */
    public static boolean onCreditCard(TransactionType kind, Card card) {
        return card != null && card.getType() == CardType.CREDIT && kind != TransactionType.CARD_PAYMENT;
    }


    /**
     * Determines the allowed transaction types based on the transaction and card.
     *
     * @param txn  the transaction
     * @param card the card associated with the transaction
     * @return a set of allowed transaction types
     */
    public static Set<TransactionType> allowedKinds(Transaction txn, Card card) {
        if (onCreditCard(txn.getKind(), card)) {
            return Set.of(txn.getKind());
        }
        if (txn.getEntryType() == EntryType.CREDIT) {
            return Set.of(TransactionType.INCOME, TransactionType.REFUND);
        }
        if (card != null && card.getType() == CardType.DEBIT) {
            return Set.of(TransactionType.EXPENSE, TransactionType.SAVING);
        }
        return Set.of(TransactionType.EXPENSE, TransactionType.SAVING, TransactionType.CARD_PAYMENT);
    }

}

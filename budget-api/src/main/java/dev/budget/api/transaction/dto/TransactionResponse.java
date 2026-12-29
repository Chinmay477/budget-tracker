package dev.budget.api.transaction.dto;

import dev.budget.api.card.dto.CardInfo;
import dev.budget.api.card.entity.Card;
import dev.budget.api.transaction.entity.Transaction;
import dev.budget.api.transaction.enums.EnteredBy;
import dev.budget.api.transaction.enums.TransactionType;
import dev.budget.api.transaction.utils.TransactionUtils;
import dev.budget.parser.dto.enums.EntryType;
import dev.budget.parser.dto.enums.PaymentMode;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionResponse(UUID id,
                                  UUID accountId,
                                  CardInfo card,
                                  boolean onCreditCard,
                                  BigDecimal amount,
                                  EntryType entryType,
                                  TransactionType kind,
                                  Instant txnTime,
                                  String counterparty,
                                  PaymentMode paymentMode,
                                  String note,
                                  EnteredBy enteredBy) {

    /**
     * Create a TransactionResponse from a Transaction entity and an optional Card entity.
     *
     * @param txn  The Transaction entity to convert.
     * @param card The Card entity associated with the transaction, can be null.
     * @return A new TransactionResponse instance.
     */
    public static TransactionResponse from(Transaction txn, Card card) {

        // Create a CardInfo object if the card is not null, otherwise set it to null
        CardInfo cardInfo = card == null ? null
                : new CardInfo(card.getId(), card.getType(), card.getName(), card.getLast4());

        // Determine if the transaction is on a credit card based on the transaction type and card type
        boolean onCreditCard = TransactionUtils.onCreditCard(txn.getKind(), card);

        return new TransactionResponse(txn.getId(), txn.getAccountId(), cardInfo, onCreditCard, txn.getAmount(),
                txn.getEntryType(), txn.getKind(), txn.getTxnTime(), txn.getCounterParty(), txn.getPaymentMode(),
                txn.getNote(), txn.getEnteredBy());
    }

}

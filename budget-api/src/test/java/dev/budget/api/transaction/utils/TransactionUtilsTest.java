package dev.budget.api.transaction.utils;

import dev.budget.api.card.entity.Card;
import dev.budget.api.card.enums.CardType;
import dev.budget.api.transaction.entity.Transaction;
import dev.budget.api.transaction.enums.TransactionType;
import dev.budget.parser.dto.enums.EntryType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The default kind and the transaction time are covered by TransactionServiceTest.
 */
class TransactionUtilsTest {

    @ParameterizedTest
    @CsvSource({
            "EXPENSE, DEBIT",
            "SAVING, DEBIT",
            "CARD_PAYMENT, DEBIT",
            "INCOME, CREDIT",
            "REFUND, CREDIT"
    })
    void entryTypeFollowsKind(TransactionType kind, EntryType entryType) {
        assertThat(TransactionUtils.entryType(kind)).isEqualTo(entryType);
    }

    @ParameterizedTest
    @CsvSource({
            "EXPENSE, CREDIT, true",
            "REFUND, CREDIT, true",
            // A card bill is paid from the account
            "CARD_PAYMENT, CREDIT, false",
            "EXPENSE, DEBIT, false",
            "EXPENSE, , false"
    })
    void knowsWhatIsOnCreditCard(TransactionType kind, CardType cardType, boolean expected) {
        assertThat(TransactionUtils.onCreditCard(kind, card(cardType))).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            // On a credit card: stays as it is
            "EXPENSE, CREDIT, EXPENSE",
            "REFUND, CREDIT, REFUND",
            // Money out with the debit card
            "EXPENSE, DEBIT, EXPENSE SAVING",
            "SAVING, DEBIT, EXPENSE SAVING",
            // Other money out, and card bills
            "EXPENSE, , EXPENSE SAVING CARD_PAYMENT",
            "SAVING, , EXPENSE SAVING CARD_PAYMENT",
            "CARD_PAYMENT, CREDIT, EXPENSE SAVING CARD_PAYMENT",
            // Money in
            "INCOME, , INCOME REFUND",
            "REFUND, , INCOME REFUND",
            "REFUND, DEBIT, INCOME REFUND"
    })
    void allowsKinds(TransactionType kind, CardType cardType, String allowed) {
        Transaction txn = Transaction.builder().kind(kind).entryType(TransactionUtils.entryType(kind)).build();

        assertThat(TransactionUtils.allowedKinds(txn, card(cardType)))
                .containsExactlyInAnyOrderElementsOf(
                        Arrays.stream(allowed.split(" ")).map(TransactionType::valueOf).toList());
    }

    private static Card card(CardType cardType) {
        return cardType == null ? null : new Card(UUID.randomUUID(), cardType, "My card", "1234");
    }
}

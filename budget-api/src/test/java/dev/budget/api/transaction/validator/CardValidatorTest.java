package dev.budget.api.transaction.validator;

import dev.budget.api.card.entity.Card;
import dev.budget.api.card.enums.CardType;
import dev.budget.api.card.service.CardService;
import dev.budget.api.error.FieldErrorException;
import dev.budget.api.transaction.enums.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class CardValidatorTest {

    private final UUID accountId = UUID.randomUUID();
    private final Card debit = card(CardType.DEBIT);
    private final Card credit = card(CardType.CREDIT);

    @Mock
    private CardService cardService;

    @InjectMocks
    private CardValidator cardValidator;

    @BeforeEach
    void setUp() {
        // Lenient because some checks fail before the cards are loaded
        lenient().when(cardService.getCards(accountId)).thenReturn(List.of(debit, credit));
    }

    @ParameterizedTest
    @CsvSource({
            "EXPENSE, DEBIT",
            "EXPENSE, CREDIT",
            "REFUND, DEBIT",
            "REFUND, CREDIT",
            "CARD_PAYMENT, CREDIT"
    })
    void returnsAllowedCard(TransactionType kind, CardType cardType) {
        Card card = cardType == CardType.DEBIT ? debit : credit;

        assertThat(cardValidator.validate(accountId, kind, card.getId())).isSameAs(card);
    }

    @ParameterizedTest
    @EnumSource(value = TransactionType.class, mode = EnumSource.Mode.EXCLUDE, names = "CARD_PAYMENT")
    void allowsNoCard(TransactionType kind) {
        assertThat(cardValidator.validate(accountId, kind, null)).isNull();
    }

    @Test
    void rejectsCardBillWithoutCard() {
        assertCardError(TransactionType.CARD_PAYMENT, null, "Choose the credit card that was paid");
    }

    @Test
    void rejectsCardBillWithDebitCard() {
        assertCardError(TransactionType.CARD_PAYMENT, debit.getId(), "Must be a credit card");
    }

    @ParameterizedTest
    @EnumSource(value = TransactionType.class, names = {"INCOME", "SAVING"})
    void rejectsCardForIncomeAndSaving(TransactionType kind) {
        assertCardError(kind, debit.getId(), "Card is not allowed for this type");
    }

    @ParameterizedTest
    @EnumSource(value = TransactionType.class, names = {"EXPENSE", "REFUND", "CARD_PAYMENT"})
    void rejectsCardOfAnotherAccount(TransactionType kind) {
        assertCardError(kind, UUID.randomUUID(), "Card does not belong to this account");
    }

    private void assertCardError(TransactionType kind, UUID cardId, String message) {
        FieldErrorException ex = catchThrowableOfType(FieldErrorException.class,
                () -> cardValidator.validate(accountId, kind, cardId));

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ex.getBody().getProperties()).containsEntry("errors", Map.of("cardId", message));
    }

    private Card card(CardType cardType) {
        Card card = new Card(accountId, cardType, "My card", "1234");
        ReflectionTestUtils.setField(card, "id", UUID.randomUUID());
        return card;
    }
}

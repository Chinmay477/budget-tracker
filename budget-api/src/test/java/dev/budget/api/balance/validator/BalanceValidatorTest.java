package dev.budget.api.balance.validator;

import dev.budget.api.balance.dto.CardDueRequest;
import dev.budget.api.balance.dto.SaveBalanceRequest;
import dev.budget.api.card.entity.Card;
import dev.budget.api.card.enums.CardType;
import dev.budget.api.card.service.CardService;
import dev.budget.api.error.FieldErrorException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class BalanceValidatorTest {

    private final UUID accountId = UUID.randomUUID();
    private final UUID debitId = UUID.randomUUID();
    private final UUID creditId = UUID.randomUUID();

    @Mock
    private CardService cardService;

    @InjectMocks
    private BalanceValidator balanceValidator;

    @BeforeEach
    void setUp() {
        // Lenient because a request without amounts fails before the cards are loaded
        lenient().when(cardService.getCards(accountId))
                .thenReturn(List.of(card(debitId, CardType.DEBIT), card(creditId, CardType.CREDIT)));
    }

    @Test
    void allowsBankBalanceOrCardDue() {
        assertThatNoException().isThrownBy(() -> balanceValidator.validate(accountId, request("0")));
        assertThatNoException().isThrownBy(() -> balanceValidator.validate(accountId, request(null, creditId)));
        assertThatNoException().isThrownBy(() -> balanceValidator.validate(accountId, request("100", creditId)));
    }

    @Test
    void rejectsRequestWithoutAmounts() {
        ResponseStatusException ex = catchThrowableOfType(ResponseStatusException.class,
                () -> balanceValidator.validate(accountId, new SaveBalanceRequest(null, null)));

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ex.getReason()).isEqualTo("Enter at least one amount");
    }

    @Test
    void rejectsDebitCard() {
        assertCardError(request("100", debitId), "cards[0].cardId", "Must be a credit card");
    }

    @Test
    void namesTheWrongCard() {
        assertCardError(request(null, creditId, UUID.randomUUID()),
                "cards[1].cardId", "Card does not belong to this account");
    }

    private void assertCardError(SaveBalanceRequest request, String field, String message) {
        FieldErrorException ex = catchThrowableOfType(FieldErrorException.class,
                () -> balanceValidator.validate(accountId, request));

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ex.getBody().getProperties()).containsEntry("errors", Map.of(field, message));
    }

    private static SaveBalanceRequest request(String bankBalance, UUID... cardIds) {
        return new SaveBalanceRequest(bankBalance == null ? null : new BigDecimal(bankBalance),
                Arrays.stream(cardIds).map(id -> new CardDueRequest(id, BigDecimal.TEN)).toList());
    }

    private Card card(UUID id, CardType cardType) {
        Card card = new Card(accountId, cardType, "My card", "1234");
        ReflectionTestUtils.setField(card, "id", id);
        return card;
    }
}

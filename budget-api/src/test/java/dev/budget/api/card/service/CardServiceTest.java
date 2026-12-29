package dev.budget.api.card.service;

import dev.budget.api.account.entity.Account;
import dev.budget.api.account.service.AccountService;
import dev.budget.api.card.entity.Card;
import dev.budget.api.card.enums.CardType;
import dev.budget.api.card.repository.CardRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CardServiceTest {

    private final UUID userId = UUID.randomUUID();
    private final UUID accountId = UUID.randomUUID();

    @Mock
    private CardRepository cardRepository;

    @Mock
    private AccountService accountService;

    @InjectMocks
    private CardService cardService;

    @ParameterizedTest
    @EnumSource(CardType.class)
    void createsCard(CardType cardType) {
        when(cardRepository.save(any(Card.class))).then(returnsFirstArg());

        Card card = cardService.createCard(accountId, cardType, "My card", "1234");

        assertThat(card.getAccountId()).isEqualTo(accountId);
        assertThat(card.getType()).isEqualTo(cardType);
        assertThat(card.getName()).isEqualTo("My card");
        assertThat(card.getLast4()).isEqualTo("1234");
        assertThat(card.isActive()).isTrue();
        verify(cardRepository).save(card);
    }

    @Test
    void rejectsUnknownAccount() {
        ResponseStatusException notFound = new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
        when(accountService.getAccount(accountId)).thenThrow(notFound);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> cardService.createCard(accountId, CardType.DEBIT, "My card", "1234"))
                .isSameAs(notFound);
        verify(cardRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(CardType.class)
    void rejectsDuplicateCard(CardType cardType) {
        when(cardRepository.existsByAccountIdAndTypeAndLast4(accountId, cardType, "1234")).thenReturn(true);

        assertThat(assertConflict(cardType, "Card already exists").getBody().getProperties())
                .containsEntry("errors", Map.of("last4", "Card already exists"));
    }

    @Test
    void rejectsSecondActiveDebitCard() {
        when(cardRepository.existsByAccountIdAndTypeAndActiveTrue(accountId, CardType.DEBIT)).thenReturn(true);

        assertThat(assertConflict(CardType.DEBIT, "Account already has an active debit card").getBody().getProperties())
                .isNull();
    }

    @Test
    void allowsManyCreditCards() {
        // Lenient because credit cards should skip this check
        lenient().when(cardRepository.existsByAccountIdAndTypeAndActiveTrue(any(), any())).thenReturn(true);
        when(cardRepository.save(any(Card.class))).then(returnsFirstArg());

        Card card = cardService.createCard(accountId, CardType.CREDIT, "Second credit card", "5678");

        verify(cardRepository).save(card);
    }

    @Test
    void getsCardsOfAccount() {
        Card debit = new Card(accountId, CardType.DEBIT, "Debit card", "1234");
        Card credit = new Card(accountId, CardType.CREDIT, "Credit card", "5678");
        when(cardRepository.findByAccountIdOrderByCreatedAt(accountId)).thenReturn(List.of(debit, credit));

        assertThat(cardService.getCards(accountId)).containsExactly(debit, credit);
    }

    @Test
    void rejectsCardListOfUnknownAccount() {
        ResponseStatusException notFound = new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
        when(accountService.getAccount(accountId)).thenThrow(notFound);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> cardService.getCards(accountId))
                .isSameAs(notFound);
    }

    @Test
    void getsCardById() {
        UUID cardId = UUID.randomUUID();
        Card card = new Card(accountId, CardType.DEBIT, "Debit card", "1234");
        when(cardRepository.findById(cardId)).thenReturn(Optional.of(card));

        assertThat(cardService.getCard(cardId)).isSameAs(card);
    }

    @Test
    void rejectsUnknownCard() {
        UUID cardId = UUID.randomUUID();
        when(cardRepository.findById(cardId)).thenReturn(Optional.empty());

        ResponseStatusException ex = catchThrowableOfType(ResponseStatusException.class,
                () -> cardService.getCard(cardId));

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(ex.getReason()).isEqualTo("Card not found");
    }

    @Test
    void findsCardInAccountsOfSameBank() {
        Card card = new Card(accountId, CardType.DEBIT, "Debit card", "1234");
        Account hdfc = account(accountId, "HDFC");
        Account other = account(UUID.randomUUID(), "OTHER");
        when(accountService.getAccounts(userId)).thenReturn(List.of(hdfc, other));
        when(cardRepository.findByAccountIdInAndTypeAndLast4(List.of(accountId), CardType.DEBIT, "1234"))
                .thenReturn(List.of(card));

        assertThat(cardService.findCard(userId, "HDFC", CardType.DEBIT, "1234")).contains(card);
    }

    @Test
    void findsNothingForUnknownCard() {
        when(accountService.getAccounts(userId)).thenReturn(List.of(account(accountId, "HDFC")));
        when(cardRepository.findByAccountIdInAndTypeAndLast4(List.of(accountId), CardType.DEBIT, "9999"))
                .thenReturn(List.of());

        assertThat(cardService.findCard(userId, "HDFC", CardType.DEBIT, "9999")).isEmpty();
    }

    @Test
    void doesNotGuessWhenCardIsUnderTwoAccounts() {
        UUID secondId = UUID.randomUUID();
        when(accountService.getAccounts(userId))
                .thenReturn(List.of(account(accountId, "HDFC"), account(secondId, "HDFC")));
        when(cardRepository.findByAccountIdInAndTypeAndLast4(List.of(accountId, secondId), CardType.CREDIT, "1234"))
                .thenReturn(List.of(
                        new Card(accountId, CardType.CREDIT, "Credit card", "1234"),
                        new Card(secondId, CardType.CREDIT, "Credit card", "1234")));

        assertThat(cardService.findCard(userId, "HDFC", CardType.CREDIT, "1234")).isEmpty();
    }

    private Account account(UUID id, String bankCode) {
        Account account = new Account(userId, bankCode, "Salary", "0000");
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }

    private ResponseStatusException assertConflict(CardType cardType, String reason) {
        ResponseStatusException ex = catchThrowableOfType(ResponseStatusException.class,
                () -> cardService.createCard(accountId, cardType, "My card", "1234"));

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(ex.getReason()).isEqualTo(reason);
        verify(cardRepository, never()).save(any());
        return ex;
    }
}

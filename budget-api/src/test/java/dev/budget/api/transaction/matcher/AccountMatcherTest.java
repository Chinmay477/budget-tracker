package dev.budget.api.transaction.matcher;

import dev.budget.api.account.entity.Account;
import dev.budget.api.account.service.AccountService;
import dev.budget.api.card.entity.Card;
import dev.budget.api.card.enums.CardType;
import dev.budget.api.card.service.CardService;
import dev.budget.api.transaction.dto.AccountMatch;
import dev.budget.parser.dto.enums.Source;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountMatcherTest {

    private final UUID userId = UUID.randomUUID();
    private final UUID accountId = UUID.randomUUID();

    @Mock
    private AccountService accountService;

    @Mock
    private CardService cardService;

    @InjectMocks
    private AccountMatcher accountMatcher;

    @Test
    void matchesAccount() {
        Account account = new Account(userId, "HDFC", "Salary", "1234");
        ReflectionTestUtils.setField(account, "id", accountId);
        when(accountService.findAccount(userId, "HDFC", "1234")).thenReturn(Optional.of(account));

        assertThat(accountMatcher.match(userId, "HDFC", Source.ACCOUNT, "1234"))
                .contains(new AccountMatch(accountId, null));
    }

    @ParameterizedTest
    @CsvSource({"DEBIT_CARD, DEBIT", "CREDIT_CARD, CREDIT"})
    void matchesCardAndItsAccount(Source source, CardType cardType) {
        UUID cardId = UUID.randomUUID();
        Card card = new Card(accountId, cardType, "My card", "5678");
        ReflectionTestUtils.setField(card, "id", cardId);
        when(cardService.findCard(userId, "HDFC", cardType, "5678")).thenReturn(Optional.of(card));

        assertThat(accountMatcher.match(userId, "HDFC", source, "5678"))
                .contains(new AccountMatch(accountId, cardId));
    }

    @ParameterizedTest
    @EnumSource(Source.class)
    void returnsEmptyForUnknownDigits(Source source) {
        // Mockito returns an empty Optional for calls that are not stubbed
        assertThat(accountMatcher.match(userId, "HDFC", source, "9999")).isEmpty();
    }
}

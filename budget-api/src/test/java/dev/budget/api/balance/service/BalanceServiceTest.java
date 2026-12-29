package dev.budget.api.balance.service;

import dev.budget.api.account.entity.Account;
import dev.budget.api.account.service.AccountService;
import dev.budget.api.balance.calculator.BalanceCalculator;
import dev.budget.api.balance.dto.AccountBalance;
import dev.budget.api.balance.dto.BalancesResponse;
import dev.budget.api.balance.dto.CardDueRequest;
import dev.budget.api.balance.dto.SaveBalanceRequest;
import dev.budget.api.balance.entity.Balance;
import dev.budget.api.balance.repository.BalanceRepository;
import dev.budget.api.balance.validator.BalanceValidator;
import dev.budget.api.transaction.enums.EnteredBy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BalanceServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-30T04:30:00Z");

    private final UUID userId = UUID.randomUUID();
    private final UUID accountId = UUID.randomUUID();
    private final UUID cardId = UUID.randomUUID();

    @Mock
    private BalanceRepository balanceRepository;

    @Mock
    private AccountService accountService;

    @Mock
    private BalanceValidator balanceValidator;

    @Mock
    private BalanceCalculator balanceCalculator;

    @Mock
    private Clock clock;

    @InjectMocks
    private BalanceService balanceService;

    @Test
    void savesBankBalanceAndCardDueWithSameTime() {
        when(clock.instant()).thenReturn(NOW);
        AccountBalance current = accountBalance(accountId);
        when(balanceCalculator.accountBalance(accountId)).thenReturn(current);

        AccountBalance response = balanceService.saveBalance(accountId, new SaveBalanceRequest(
                new BigDecimal("18230.50"), List.of(new CardDueRequest(cardId, new BigDecimal("-20.00")))));

        ArgumentCaptor<Balance> captor = ArgumentCaptor.forClass(Balance.class);
        verify(balanceRepository, times(2)).save(captor.capture());
        assertBalance(captor.getAllValues().get(0), null, "18230.50");
        assertBalance(captor.getAllValues().get(1), cardId, "-20.00");
        assertThat(response).isSameAs(current);

        // The answer must already include the new amounts
        InOrder order = inOrder(balanceRepository, balanceCalculator);
        order.verify(balanceRepository, times(2)).save(any());
        order.verify(balanceCalculator).accountBalance(accountId);
    }

    @Test
    void savesOnlyWhatWasTyped() {
        when(clock.instant()).thenReturn(NOW);

        balanceService.saveBalance(accountId, new SaveBalanceRequest(null,
                List.of(new CardDueRequest(cardId, BigDecimal.ZERO))));

        ArgumentCaptor<Balance> captor = ArgumentCaptor.forClass(Balance.class);
        verify(balanceRepository).save(captor.capture());
        assertBalance(captor.getValue(), cardId, "0");
    }

    @Test
    void savesNothingForUnknownAccount() {
        ResponseStatusException notFound = new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
        when(accountService.getAccount(accountId)).thenThrow(notFound);

        assertThatThrownBy(() -> balanceService.saveBalance(accountId, new SaveBalanceRequest(BigDecimal.TEN, null)))
                .isSameAs(notFound);
        verifyNoInteractions(balanceRepository);
    }

    @Test
    void savesNothingWhenRequestIsInvalid() {
        SaveBalanceRequest request = new SaveBalanceRequest(null, null);
        ResponseStatusException invalid = new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid");
        doThrow(invalid).when(balanceValidator).validate(accountId, request);

        assertThatThrownBy(() -> balanceService.saveBalance(accountId, request)).isSameAs(invalid);
        verifyNoInteractions(balanceRepository);
    }

    @Test
    void getsBalancesOfAllAccounts() {
        UUID secondId = UUID.randomUUID();
        AccountBalance first = accountBalance(accountId);
        AccountBalance second = accountBalance(secondId);
        BalancesResponse total = new BalancesResponse(null, BigDecimal.ZERO, null, List.of(first, second));
        when(accountService.getAccounts(userId)).thenReturn(List.of(account(accountId), account(secondId)));
        when(balanceCalculator.accountBalance(accountId)).thenReturn(first);
        when(balanceCalculator.accountBalance(secondId)).thenReturn(second);
        when(balanceCalculator.total(List.of(first, second))).thenReturn(total);

        assertThat(balanceService.getBalances(userId)).isSameAs(total);
    }

    private void assertBalance(Balance balance, UUID expectedCardId, String amount) {
        assertThat(balance.getAccountId()).isEqualTo(accountId);
        assertThat(balance.getCardId()).isEqualTo(expectedCardId);
        assertThat(balance.getAmount()).isEqualByComparingTo(amount);
        assertThat(balance.getAsOf()).isEqualTo(NOW);
        assertThat(balance.getEnteredBy()).isEqualTo(EnteredBy.MANUAL);
    }

    private Account account(UUID id) {
        Account account = new Account(userId, "HDFC", "Salary", "1234");
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }

    private static AccountBalance accountBalance(UUID id) {
        return new AccountBalance(id, null, null, BigDecimal.ZERO, null, List.of());
    }
}

package dev.budget.api.account.service;

import dev.budget.api.account.entity.Account;
import dev.budget.api.account.repository.AccountRepository;
import dev.budget.api.bank.service.BankService;
import dev.budget.api.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    private final UUID userId = UUID.randomUUID();

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private UserService userService;

    @Mock
    private BankService bankService;

    @InjectMocks
    private AccountService accountService;

    @Test
    void createsAccount() {
        when(accountRepository.save(any(Account.class))).then(returnsFirstArg());

        Account account = accountService.createAccount(userId, "HDFC", "Salary", "1234");

        assertThat(account.getUserId()).isEqualTo(userId);
        assertThat(account.getBankCode()).isEqualTo("HDFC");
        assertThat(account.getName()).isEqualTo("Salary");
        assertThat(account.getLast4()).isEqualTo("1234");
        assertThat(account.isActive()).isTrue();
        verify(accountRepository).save(account);
    }

    @Test
    void rejectsUnknownUser() {
        ResponseStatusException notFound = new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        when(userService.getUser(userId)).thenThrow(notFound);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> accountService.createAccount(userId, "HDFC", "Salary", "1234"))
                .isSameAs(notFound);
        verify(accountRepository, never()).save(any());
    }

    @Test
    void rejectsUnsupportedBank() {
        ResponseStatusException notSupported = new ResponseStatusException(HttpStatus.BAD_REQUEST, "Bank not supported");
        when(bankService.getSupportedBank("OTHER")).thenThrow(notSupported);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> accountService.createAccount(userId, "OTHER", "Salary", "1234"))
                .isSameAs(notSupported);
        verify(accountRepository, never()).save(any());
    }

    @Test
    void rejectsDuplicateAccount() {
        when(accountRepository.existsByUserIdAndBankCodeAndLast4(userId, "HDFC", "1234")).thenReturn(true);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> accountService.createAccount(userId, "HDFC", "Salary", "1234"))
                .satisfies(ex -> {
                    assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getReason()).isEqualTo("Account already exists");
                    assertThat(ex.getBody().getProperties()).containsEntry("errors", Map.of("last4", "Account already exists"));
                });
        verify(accountRepository, never()).save(any());
    }

    @Test
    void getsAccount() {
        UUID id = UUID.randomUUID();
        Account account = new Account(userId, "HDFC", "Salary", "1234");
        when(accountRepository.findById(id)).thenReturn(Optional.of(account));

        assertThat(accountService.getAccount(id)).isSameAs(account);
    }

    @Test
    void rejectsUnknownAccount() {
        UUID id = UUID.randomUUID();
        when(accountRepository.findById(id)).thenReturn(Optional.empty());

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> accountService.getAccount(id))
                .satisfies(ex -> {
                    assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(ex.getReason()).isEqualTo("Account not found");
                });
    }

    @Test
    void getsAccountsOfUser() {
        Account salary = new Account(userId, "HDFC", "Salary", "1234");
        Account savings = new Account(userId, "HDFC", "Savings", "5678");
        when(accountRepository.findByUserIdOrderByCreatedAt(userId)).thenReturn(List.of(salary, savings));

        assertThat(accountService.getAccounts(userId)).containsExactly(salary, savings);
    }

    @Test
    void rejectsAccountListOfUnknownUser() {
        ResponseStatusException notFound = new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        when(userService.getUser(userId)).thenThrow(notFound);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> accountService.getAccounts(userId))
                .isSameAs(notFound);
    }

    @Test
    void updatesAccount() {
        UUID id = UUID.randomUUID();
        Account account = new Account(userId, "OLD", "Old name", "1234");
        when(accountRepository.findById(id)).thenReturn(Optional.of(account));

        Account updated = accountService.updateAccount(id, "HDFC", "Salary", "5678");

        assertThat(updated).isSameAs(account);
        assertThat(account.getUserId()).isEqualTo(userId);
        assertThat(account.getBankCode()).isEqualTo("HDFC");
        assertThat(account.getName()).isEqualTo("Salary");
        assertThat(account.getLast4()).isEqualTo("5678");
    }

    @Test
    void rejectsUpdateToExistingAccount() {
        UUID id = UUID.randomUUID();
        Account account = new Account(userId, "HDFC", "Salary", "1234");
        when(accountRepository.findById(id)).thenReturn(Optional.of(account));
        when(accountRepository.existsByUserIdAndBankCodeAndLast4AndIdNot(userId, "HDFC", "5678", id)).thenReturn(true);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> accountService.updateAccount(id, "HDFC", "Salary", "5678"))
                .satisfies(ex -> {
                    assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getReason()).isEqualTo("Account already exists");
                    assertThat(ex.getBody().getProperties()).containsEntry("errors", Map.of("last4", "Account already exists"));
                });
        assertThat(account.getLast4()).isEqualTo("1234");
    }

    @Test
    void rejectsUpdateToUnsupportedBank() {
        UUID id = UUID.randomUUID();
        Account account = new Account(userId, "HDFC", "Salary", "1234");
        ResponseStatusException notSupported = new ResponseStatusException(HttpStatus.BAD_REQUEST, "Bank not supported");
        when(accountRepository.findById(id)).thenReturn(Optional.of(account));
        when(bankService.getSupportedBank("OTHER")).thenThrow(notSupported);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> accountService.updateAccount(id, "OTHER", "Salary", "1234"))
                .isSameAs(notSupported);
        assertThat(account.getBankCode()).isEqualTo("HDFC");
    }

    @Test
    void rejectsUpdateOfUnknownAccount() {
        UUID id = UUID.randomUUID();
        when(accountRepository.findById(id)).thenReturn(Optional.empty());

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> accountService.updateAccount(id, "HDFC", "Salary", "1234"))
                .satisfies(ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void findsAccountByLast4() {
        Account account = new Account(userId, "HDFC", "Salary", "1234");
        when(accountRepository.findByUserIdAndBankCodeAndLast4(userId, "HDFC", "1234")).thenReturn(Optional.of(account));

        assertThat(accountService.findAccount(userId, "HDFC", "1234")).contains(account);
        assertThat(accountService.findAccount(userId, "HDFC", "9999")).isEmpty();
    }
}

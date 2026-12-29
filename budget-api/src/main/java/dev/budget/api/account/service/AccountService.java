package dev.budget.api.account.service;

import dev.budget.api.account.entity.Account;
import dev.budget.api.account.repository.AccountRepository;
import dev.budget.api.bank.service.BankService;
import dev.budget.api.error.FieldErrorException;
import dev.budget.api.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AccountService {

    private final AccountRepository accountRepository;
    private final UserService userService;
    private final BankService bankService;

    /**
     * Creates a new account for the specified user, bank, and account details.
     *
     * @param userId   the UUID of the user
     * @param bankCode the code of the bank
     * @param name     the name of the account
     * @param last4    the last 4 digits of the account number
     * @return the created Account object
     * @throws ResponseStatusException if the user or bank is not found, or if the account already exists
     */
    @Transactional
    public Account createAccount(UUID userId, String bankCode, String name, String last4) {

        // Validate user, it throws an exception if the user does not exist
        userService.getUser(userId);
        // Validate bank, it throws an exception if the bank is not supported
        bankService.getSupportedBank(bankCode);

        // Check if the account already exists for the user with the same bank code and last 4 digits
        if (accountRepository.existsByUserIdAndBankCodeAndLast4(userId, bankCode, last4)) {
            log.warn("Account not created: account already exists");
            throw new FieldErrorException(HttpStatus.CONFLICT, "last4", "Account already exists");
        }

        Account account = accountRepository.save(new Account(userId, bankCode, name, last4));
        log.info("Created account {}", account.getId());
        return account;
    }


    /**
     * Retrieves an account by its unique identifier.
     *
     * @param accountId the UUID of the account
     * @return the Account object if found
     * @throws ResponseStatusException if the account is not found
     */
    @Transactional(readOnly = true)
    public Account getAccount(UUID accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
    }


    /**
     * Retrieves all accounts for the specified user.
     *
     * @param userId the UUID of the user
     * @return a list of Account objects
     * @throws ResponseStatusException if the user is not found
     */
    @Transactional(readOnly = true)
    public List<Account> getAccounts(UUID userId) {
        userService.getUser(userId); // 404 if the user does not exist
        return accountRepository.findByUserIdOrderByCreatedAt(userId);
    }


    /**
     * Finds an account for the specified user, bank code, and last 4 digits.
     *
     * @param userId   the UUID of the user
     * @param bankCode the code of the bank
     * @param last4    the last 4 digits of the account number
     * @return an Optional containing the Account if found, or empty if not found
     */
    @Transactional(readOnly = true)
    public Optional<Account> findAccount(UUID userId, String bankCode, String last4) {
        return accountRepository.findByUserIdAndBankCodeAndLast4(userId, bankCode, last4);
    }


    /**
     * Updates an existing account with new details.
     *
     * @param accountId the UUID of the account to update
     * @param bankCode  the new bank code
     * @param name      the new name of the account
     * @param last4     the new last 4 digits of the account number
     * @return the updated Account object
     * @throws ResponseStatusException if the account is not found or if an account with the same details already exists
     */
    @Transactional
    public Account updateAccount(UUID accountId, String bankCode, String name, String last4) {

        Account account = getAccount(accountId);
        bankService.getSupportedBank(bankCode);

        if (accountRepository.existsByUserIdAndBankCodeAndLast4AndIdNot(account.getUserId(), bankCode, last4, accountId)) {
            log.warn("Account not updated: account already exists");
            throw new FieldErrorException(HttpStatus.CONFLICT, "last4", "Account already exists");
        }

        account.update(bankCode, name, last4);
        log.info("Updated account {}", accountId);
        return account;
    }

}

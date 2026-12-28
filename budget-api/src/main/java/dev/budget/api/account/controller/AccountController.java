package dev.budget.api.account.controller;

import dev.budget.api.account.entity.Account;
import dev.budget.api.account.service.AccountService;
import dev.budget.api.account.dto.AccountResponse;
import dev.budget.api.account.dto.AccountRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    /**
     * Creates a new account for the specified user.
     *
     * @param userId  the UUID of the user
     * @param request the request body containing account details
     * @return the created AccountResponse object
     */
    @PostMapping("/users/{userId}/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse createAccount(@PathVariable UUID userId, @Valid @RequestBody AccountRequest request) {

        Account account = accountService.createAccount(userId, request.bankCode(), request.name(), request.last4());
        return AccountResponse.from(account);
    }

    /**
     * Retrieves all accounts for the specified user.
     *
     * @param userId the UUID of the user
     * @return a list of AccountResponse objects
     */
    @GetMapping("/users/{userId}/accounts")
    @ResponseStatus(HttpStatus.OK)
    public List<AccountResponse> getAccounts(@PathVariable UUID userId) {
        return accountService.getAccounts(userId).stream()
                .map(AccountResponse::from)
                .toList();
    }

    /**
     * Updates an existing account with the specified accountId.
     *
     * @param accountId the UUID of the account to be updated
     * @param request   the request body containing updated account details
     * @return the updated AccountResponse object
     */
    @PutMapping("/accounts/{accountId}")
    public AccountResponse updateAccount(@PathVariable UUID accountId, @Valid @RequestBody AccountRequest request) {
        Account account = accountService.updateAccount(accountId, request.bankCode(), request.name(), request.last4());
        return AccountResponse.from(account);
    }

}

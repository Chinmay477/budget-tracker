package dev.budget.api.account.controller;

import dev.budget.api.account.entity.Account;
import dev.budget.api.account.service.AccountService;
import dev.budget.api.account.dto.AccountResponse;
import dev.budget.api.account.dto.CreateAccountRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/users/{userId}/accounts")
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
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse createAccount(@PathVariable UUID userId, @Valid @RequestBody CreateAccountRequest request) {

        Account account = accountService.createAccount(userId, request.bankCode(), request.name(), request.last4());
        return AccountResponse.from(account);
    }

    /**
     * Retrieves all accounts for the specified user.
     *
     * @param userId the UUID of the user
     * @return a list of AccountResponse objects
     */
    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public List<AccountResponse> getAccounts(@PathVariable UUID userId) {
        return accountService.getAccounts(userId).stream()
                .map(AccountResponse::from)
                .toList();
    }
}

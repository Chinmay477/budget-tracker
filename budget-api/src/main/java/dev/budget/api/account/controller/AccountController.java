package dev.budget.api.account.controller;

import dev.budget.api.account.entity.Account;
import dev.budget.api.account.service.AccountService;
import dev.budget.api.account.dto.AccountResponse;
import dev.budget.api.account.dto.CreateAccountRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/users/{userId}/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse createAccount(@PathVariable UUID userId, @Valid @RequestBody CreateAccountRequest request) {

        Account account = accountService.createAccount(userId, request.bankCode(), request.name(), request.last4());
        return AccountResponse.from(account);
    }

}

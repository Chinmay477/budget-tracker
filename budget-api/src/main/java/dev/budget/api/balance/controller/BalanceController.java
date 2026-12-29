package dev.budget.api.balance.controller;

import dev.budget.api.balance.dto.AccountBalance;
import dev.budget.api.balance.dto.BalancesResponse;
import dev.budget.api.balance.dto.SaveBalanceRequest;
import dev.budget.api.balance.service.BalanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class BalanceController {

    private final BalanceService balanceService;

    @PostMapping("/accounts/{accountId}/balances")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountBalance saveBalance(@PathVariable UUID accountId, @Valid @RequestBody SaveBalanceRequest request) {
        return balanceService.saveBalance(accountId, request);
    }

    @GetMapping("/users/{userId}/balances")
    public BalancesResponse getBalances(@PathVariable UUID userId) {
        return balanceService.getBalances(userId);
    }
}

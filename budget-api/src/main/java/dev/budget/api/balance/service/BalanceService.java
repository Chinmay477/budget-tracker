package dev.budget.api.balance.service;

import dev.budget.api.account.service.AccountService;
import dev.budget.api.balance.calculator.BalanceCalculator;
import dev.budget.api.balance.dto.AccountBalance;
import dev.budget.api.balance.dto.BalancesResponse;
import dev.budget.api.balance.dto.CardDueRequest;
import dev.budget.api.balance.dto.SaveBalanceRequest;
import dev.budget.api.balance.entity.Balance;
import dev.budget.api.balance.repository.BalanceRepository;
import dev.budget.api.balance.validator.BalanceValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class BalanceService {

    private final BalanceRepository balanceRepository;
    private final AccountService accountService;
    private final BalanceValidator balanceValidator;
    private final BalanceCalculator balanceCalculator;
    private final Clock clock;

    /**
     * Saves the balance for the given account ID based on the provided SaveBalanceRequest.
     * Validates the request and ensures that at least one amount is provided (bank balance or card dues).
     * Saves the bank balance and card dues to the database.
     *
     * @param accountId the UUID of the account
     * @param request   the SaveBalanceRequest containing bank balance and card dues
     * @return the current balance of the account
     */
    @Transactional
    public AccountBalance saveBalance(UUID accountId, SaveBalanceRequest request) {

        // Validate the account, this will throw an exception if the account does not exist
        accountService.getAccount(accountId);
        // Validate the balance request, this will throw an exception if the request is invalid
        balanceValidator.validate(accountId, request);

        Instant now = clock.instant();
        // Save the bank balance if provided
        if (request.bankBalance() != null) {
            balanceRepository.save(new Balance(accountId, null, request.bankBalance(), now));
        }
        // Save each card due if provided
        for (CardDueRequest card : request.cards()) {
            balanceRepository.save(new Balance(accountId, card.cardId(), card.due(), now));
        }
        log.info("Balance saved for account {}", accountId);
        return balanceCalculator.accountBalance(accountId);
    }

    /**
     * Retrieves the current balances of all accounts of the user.
     *
     * @param userId the UUID of the user
     * @return the balance of each account and the totals
     */
    @Transactional(readOnly = true)
    public BalancesResponse getBalances(UUID userId) {
        List<AccountBalance> accounts = accountService.getAccounts(userId).stream()
                .map(account -> balanceCalculator.accountBalance(account.getId()))
                .toList();
        return balanceCalculator.total(accounts);
    }
}

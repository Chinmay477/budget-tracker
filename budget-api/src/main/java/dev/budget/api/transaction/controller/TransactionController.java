package dev.budget.api.transaction.controller;

import dev.budget.api.transaction.dto.ChangeKindRequest;
import dev.budget.api.transaction.dto.CreateTransactionRequest;
import dev.budget.api.transaction.dto.TransactionListResponse;
import dev.budget.api.transaction.dto.TransactionResponse;
import dev.budget.api.transaction.enums.TransactionSource;
import dev.budget.api.transaction.service.TransactionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;

    /**
     * Creates a new transaction for the specified account.
     *
     * @param accountId the UUID of the account
     * @param request   the request body containing transaction details
     * @return the created transaction response
     */
    @PostMapping("/accounts/{accountId}/transactions")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse createTransaction(@PathVariable UUID accountId,
                                                 @Valid @RequestBody CreateTransactionRequest request) {
        return transactionService.createTransaction(accountId, request);
    }


    /**
     * Retrieves a paginated list of transactions for the specified user, filtered by source, account, and card.
     *
     * @param userId    the UUID of the user
     * @param source    the source of transactions (ALL, ACCOUNT, CREDIT_CARD)
     * @param accountId optional UUID of the account to filter transactions
     * @param cardId    optional UUID of the card to filter transactions
     * @param page      the page number for pagination (default is 0)
     * @param size      the number of items per page for pagination (default is 50)
     * @return a response containing a list of transactions and a flag indicating if there are more pages
     */
    @GetMapping("/users/{userId}/transactions")
    @ResponseStatus(HttpStatus.OK)
    public TransactionListResponse getTransactions(@PathVariable UUID userId,
                                                   @RequestParam(defaultValue = "ALL") TransactionSource source,
                                                   @RequestParam(required = false) UUID accountId,
                                                   @RequestParam(required = false) UUID cardId,
                                                   @RequestParam(defaultValue = "0") @Min(0) int page,
                                                   @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size) {

        return transactionService.getTransactions(userId, source, accountId, cardId, page, size);
    }


    /**
     * Changes the kind of transaction and optionally updates the associated card.
     *
     * @param transactionId the UUID of the transaction to change
     * @param request       the request body containing the new kind and optional card ID
     * @return the updated transaction response
     */
    @PatchMapping("/transactions/{transactionId}")
    @ResponseStatus(HttpStatus.OK)
    public TransactionResponse changeKind(@PathVariable UUID transactionId,
                                          @Valid @RequestBody ChangeKindRequest request) {
        return transactionService.changeKind(transactionId, request);
    }

}

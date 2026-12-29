package dev.budget.api.transaction.service;

import dev.budget.api.account.entity.Account;
import dev.budget.api.account.service.AccountService;
import dev.budget.api.card.entity.Card;
import dev.budget.api.card.service.CardService;
import dev.budget.api.error.FieldErrorException;
import dev.budget.api.transaction.dto.*;
import dev.budget.api.transaction.entity.Transaction;
import dev.budget.api.transaction.entity.UnparsedEmail;
import dev.budget.api.transaction.enums.EnteredBy;
import dev.budget.api.transaction.enums.TransactionSource;
import dev.budget.api.transaction.enums.TransactionType;
import dev.budget.api.transaction.enums.UnparsedReason;
import dev.budget.api.transaction.matcher.AccountMatcher;
import dev.budget.api.transaction.repository.TransactionRepository;
import dev.budget.api.transaction.repository.UnparsedEmailRepository;
import dev.budget.api.transaction.utils.TransactionUtils;
import dev.budget.api.transaction.validator.CardValidator;
import dev.budget.api.user.service.UserService;
import dev.budget.parser.EmailParser;
import dev.budget.parser.dto.ParsedTransaction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionService {

    private final AccountMatcher accountMatcher;
    private final EmailParser emailParser;
    private final TransactionRepository transactionRepository;
    private final UnparsedEmailRepository unparsedEmailRepository;
    private final AccountService accountService;
    private final UserService userService;
    private final CardService cardService;
    private final CardValidator cardValidator;
    private final Clock clock;

    private static final String BANK_CODE = "HDFC";

    /**
     * Saves a bank email as a transaction. If it cannot be read or matched to an account,
     * it goes to the review queue instead. An email that was already processed is skipped,
     * and so is a transaction that happened before the start time.
     *
     * @param userId    the UUID of the user
     * @param email     the bank email to save
     * @param startTime transactions before this time are not saved
     * @return true if a transaction was saved, false if the email was skipped or sent to review
     */
    @Transactional
    public boolean saveEmail(UUID userId, BankEmail email, Instant startTime) {

        // Validate if the email has already been processed to avoid duplicates
        if (isProcessed(userId, email.messageId())) {
            log.info("Email skipped: already processed");
            return false;
        }

        // Parse the email to extract transaction details
        Optional<ParsedTransaction> parsed = emailParser.parseHtml(email.html());
        if (parsed.isEmpty()) {
            log.warn("Email sent to review: could not parse transaction");
            saveForReview(userId, email, UnparsedReason.NO_TEMPLATE);
            return false;
        }

        // Skip a transaction from before the start time, even if its email came later
        ParsedTransaction txn = parsed.get();
        Instant txnTime = TransactionUtils.txnTime(txn, email.receivedAt());
        if (txnTime.isBefore(startTime)) {
            log.info("Email skipped: transaction is before the start time");
            return false;
        }

        // Match the parsed transaction to an account
        Optional<AccountMatch> match = accountMatcher.match(userId, BANK_CODE, txn.source(), txn.last4());
        if (match.isEmpty()) {
            log.warn("Email sent to review: could not match account");
            saveForReview(userId, email, UnparsedReason.UNKNOWN_ACCOUNT);
            return false;
        }
        UUID accountId = match.get().accountId();

        // Check if the transaction already exists based on account ID, reference number, and entry type
        if (txn.refNo() != null && transactionRepository.existsByAccountIdAndRefNoAndEntryType(
                accountId, txn.refNo(), txn.entryType())) {
            log.info("Email skipped: bank reference already saved");
            return false;
        }

        // Save the transaction to the database
        Transaction saved = transactionRepository.save(Transaction.builder()
                .userId(userId)
                .accountId(accountId)
                .cardId(match.get().cardId())
                .amount(txn.amount())
                .entryType(txn.entryType())
                .kind(TransactionUtils.defaultKind(txn))
                .txnTime(txnTime)
                .counterParty(txn.counterparty())
                .counterPartyVpa(txn.vpa())
                .paymentMode(txn.paymentMode())
                .enteredBy(EnteredBy.EMAIL)
                .refNo(txn.refNo())
                .emailMessageId(email.messageId())
                .build());
        log.info("Transaction created: {}", saved.getId());
        return true;
    }


    /**
     * Creates a manual transaction for the specified account.
     *
     * @param accountId the UUID of the account
     * @param request   the request containing transaction details
     * @return the response containing the created transaction details
     */
    @Transactional
    public TransactionResponse createTransaction(UUID accountId, CreateTransactionRequest request) {

        // Validate if the account exists, it throws an exception if the account is not found
        Account account = accountService.getAccount(accountId);

        // Validate if the transaction time is not in the future (more than 2 minutes ahead of the current time)
        if (request.txnTime().isAfter(clock.instant().plus(Duration.ofMinutes(2)))) {
            throw new FieldErrorException(HttpStatus.BAD_REQUEST, "txnTime", "must not be in the future");
        }

        // Validate the card associated with the transaction, it throws an exception if the card is not valid
        Card card = cardValidator.validate(accountId, request.kind(), request.cardId());

        // Save the transaction to the database with the provided details and mark it as manually entered
        Transaction saved = transactionRepository.save(Transaction.builder()
                .userId(account.getUserId())
                .accountId(accountId)
                .cardId(request.cardId())
                .amount(request.amount())
                .entryType(TransactionUtils.entryType(request.kind()))
                .kind(request.kind())
                .txnTime(request.txnTime())
                .counterParty(request.counterparty())
                .paymentMode(request.paymentMode())
                .note(request.note())
                .enteredBy(EnteredBy.MANUAL)
                .build());
        log.info("Manual Transaction created: {}", saved.getId());
        return TransactionResponse.from(saved, card);
    }


    /**
     * Saves an email to the review queue with the specified reason.
     *
     * @param userId the UUID of the user
     * @param email  the bank email to save for review
     * @param reason the reason why the email could not be processed
     */
    private void saveForReview(UUID userId, BankEmail email, UnparsedReason reason) {
        unparsedEmailRepository.save(UnparsedEmail.builder()
                .userId(userId)
                .emailMessageId(email.messageId())
                .sender(email.sender())
                .subject(email.subject())
                .receivedAt(email.receivedAt())
                .reason(reason)
                .build());
        log.warn("Email sent to review: {}", reason);
    }


    /**
     * Retrieves a paginated list of transactions for the specified user, filtered by source, account ID, and card ID.
     *
     * @param userId    the UUID of the user
     * @param source    the source of the transactions (ALL, ACCOUNT, CREDIT_CARD)
     * @param accountId the UUID of the account to filter by (optional)
     * @param cardId    the UUID of the card to filter by (optional)
     * @param page      the page number to retrieve (0-based)
     * @param size      the number of transactions per page
     * @return a TransactionListResponse containing the list of transactions and pagination information
     */
    public TransactionListResponse getTransactions(UUID userId, TransactionSource source, UUID accountId, UUID cardId,
                                                   int page, int size) {

        // Validate if the user exists, it throws an exception if the user is not found
        userService.getUser(userId);

        // Determine the onCreditCard filter based on the transaction source
        Boolean onCreditCard = switch (source) {
            case ALL -> null;
            case ACCOUNT -> false;
            case CREDIT_CARD -> true;
        };

        // Retrieve a slice of transactions based on the provided filters and pagination parameters
        Slice<TransactionWithCard> transactionsPage = transactionRepository.search(
                userId, accountId, cardId, onCreditCard, PageRequest.of(page, size));

        // Map the retrieved transactions to TransactionResponse objects and collect them into a list
        List<TransactionResponse> items = transactionsPage.getContent().stream()
                .map(row -> TransactionResponse.from(row.transaction(), row.card()))
                .toList();

        return new TransactionListResponse(items, transactionsPage.hasNext());
    }


    /**
     * Changes the kind of transaction and updates the associated card if applicable.
     *
     * @param transactionId the UUID of the transaction to change
     * @param request       the request containing the new kind and optional card ID
     * @return the response containing the updated transaction details
     */
    @Transactional
    public TransactionResponse changeKind(UUID transactionId, ChangeKindRequest request) {

        // Retrieve the transaction by its ID, throwing a 404 error if not found
        Transaction txn = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));

        // Retrieve the card associated with the transaction, if any
        Card card = txn.getCardId() == null ? null : cardService.getCard(txn.getCardId());

        // Validate if the requested transaction kind is allowed for the current transaction and card, throwing a 400 error if not allowed
        if (!TransactionUtils.allowedKinds(txn, card).contains(request.kind())) {
            throw new FieldErrorException(HttpStatus.BAD_REQUEST, "kind", "Not allowed for this transaction");
        }

        // Validate the card for the new transaction kind, if applicable
        if (request.kind() == TransactionType.CARD_PAYMENT) {
            card = cardValidator.validate(txn.getAccountId(), request.kind(), request.cardId());
        } else if (request.cardId() != null) {
            throw new FieldErrorException(HttpStatus.BAD_REQUEST, "cardId", "Only allowed for a card bill");
        } else if (txn.getKind() == TransactionType.CARD_PAYMENT) {
            // No longer a card bill, so remove the card that was paid
            card = null;
        }

        // Change the transaction kind and update the card ID if applicable
        txn.changeKind(request.kind(), card == null ? null : card.getId());
        log.info("Transaction kind changed: {}", transactionId);
        return TransactionResponse.from(txn, card);
    }

    /**
     * Checks if a bank email has already been processed for the specified user.
     *
     * @param userId    the UUID of the user
     * @param messageId the message ID of the bank email
     * @return true if the email has already been processed, false otherwise
     */
    @Transactional(readOnly = true)
    public boolean isProcessed(UUID userId, String messageId) {
        return transactionRepository.existsByUserIdAndEmailMessageId(userId, messageId)
                || unparsedEmailRepository.existsByUserIdAndEmailMessageId(userId, messageId);
    }

}

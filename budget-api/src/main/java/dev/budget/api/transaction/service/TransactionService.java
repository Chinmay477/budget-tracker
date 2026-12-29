package dev.budget.api.transaction.service;

import dev.budget.api.transaction.dto.AccountMatch;
import dev.budget.api.transaction.dto.BankEmail;
import dev.budget.api.transaction.entity.Transaction;
import dev.budget.api.transaction.entity.UnparsedEmail;
import dev.budget.api.transaction.enums.EnteredBy;
import dev.budget.api.transaction.enums.TransactionType;
import dev.budget.api.transaction.enums.UnparsedReason;
import dev.budget.api.transaction.matcher.AccountMatcher;
import dev.budget.api.transaction.repository.TransactionRepository;
import dev.budget.api.transaction.repository.UnparsedEmailRepository;
import dev.budget.parser.EmailParser;
import dev.budget.parser.dto.ParsedTransaction;
import dev.budget.parser.dto.enums.EntryType;
import dev.budget.parser.dto.enums.Source;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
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

    private static final String BANK_CODE = "HDFC";
    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    /**
     * Saves a bank email as a transaction. If it cannot be read or matched to an account,
     * it goes to the review queue instead. An email that was already processed is skipped.
     *
     * @param userId the UUID of the user
     * @param email  the bank email to save
     */
    @Transactional
    public void saveEmail(UUID userId, BankEmail email) {

        // Validate if the email has already been processed to avoid duplicates
        if (transactionRepository.existsByUserIdAndEmailMessageId(userId, email.messageId())
                || unparsedEmailRepository.existsByUserIdAndEmailMessageId(userId, email.messageId())) {
            log.info("Email skipped: already processed");
            return;
        }

        // Parse the email to extract transaction details
        Optional<ParsedTransaction> parsed = emailParser.parseHtml(email.html());
        if (parsed.isEmpty()) {
            log.warn("Email sent to review: could not parse transaction");
            saveForReview(userId, email, UnparsedReason.NO_TEMPLATE);
            return;
        }

        // Match the parsed transaction to an account
        ParsedTransaction txn = parsed.get();
        Optional<AccountMatch> match = accountMatcher.match(userId, BANK_CODE, txn.source(), txn.last4());
        if (match.isEmpty()) {
            log.warn("Email sent to review: could not match account");
            saveForReview(userId, email, UnparsedReason.UNKNOWN_ACCOUNT);
            return;
        }
        UUID accountId = match.get().accountId();

        // Check if the transaction already exists based on account ID, reference number, and entry type
        if (txn.refNo() != null && transactionRepository.existsByAccountIdAndRefNoAndEntryType(
                accountId, txn.refNo(), txn.entryType())) {
            log.info("Email skipped: bank reference already saved");
            return;
        }

        // Save the transaction to the database
        Transaction saved = transactionRepository.save(Transaction.builder()
                .userId(userId)
                .accountId(accountId)
                .cardId(match.get().cardId())
                .amount(txn.amount())
                .entryType(txn.entryType())
                .kind(defaultKind(txn))
                .txnTime(txnTime(txn, email.receivedAt()))
                .counterParty(txn.counterparty())
                .counterPartyVpa(txn.vpa())
                .paymentMode(txn.paymentMode())
                .enteredBy(EnteredBy.EMAIL)
                .refNo(txn.refNo())
                .emailMessageId(email.messageId())
                .build());
        log.info("Transaction created: {}", saved.getId());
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
     * Determines the default transaction type based on the entry type and source of the parsed transaction.
     *
     * @param txn the parsed transaction
     * @return the default transaction type
     */
    private TransactionType defaultKind(ParsedTransaction txn) {
        if (txn.entryType() == EntryType.DEBIT) {
            return TransactionType.EXPENSE;
        }
        return txn.source() == Source.CREDIT_CARD ? TransactionType.REFUND : TransactionType.INCOME;
    }


    /**
     * Determines the transaction time based on the parsed transaction and the received time of the email.
     * If the parsed transaction does not have a time, it uses the received time of the email if it is on the same day,
     * otherwise it defaults to midnight.
     *
     * @param txn        the parsed transaction
     * @param receivedAt the time the email was received
     * @return the determined transaction time as an Instant
     */
    private Instant txnTime(ParsedTransaction txn, Instant receivedAt) {
        LocalTime time = txn.time();
        if (time == null) {
            // UPI emails have only a date, so use the time the email arrived if it came the same day
            LocalDateTime received = LocalDateTime.ofInstant(receivedAt, INDIA);
            time = received.toLocalDate().equals(txn.date()) ? received.toLocalTime() : LocalTime.MIDNIGHT;
        }
        return txn.date().atTime(time).atZone(INDIA).toInstant();
    }

}

package dev.budget.api.transaction.service;

import dev.budget.api.transaction.dto.AccountMatch;
import dev.budget.api.transaction.dto.BankEmail;
import dev.budget.api.transaction.entity.Transaction;
import dev.budget.api.transaction.entity.UnparsedEmail;
import dev.budget.api.transaction.enums.EnteredBy;
import dev.budget.api.transaction.enums.ReviewStatus;
import dev.budget.api.transaction.enums.TransactionType;
import dev.budget.api.transaction.enums.UnparsedReason;
import dev.budget.api.transaction.matcher.AccountMatcher;
import dev.budget.api.transaction.repository.TransactionRepository;
import dev.budget.api.transaction.repository.UnparsedEmailRepository;
import dev.budget.parser.EmailParser;
import dev.budget.parser.dto.ParsedTransaction;
import dev.budget.parser.dto.enums.EntryType;
import dev.budget.parser.dto.enums.PaymentMode;
import dev.budget.parser.dto.enums.Source;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    private static final String HTML = "<p>bank email</p>";
    private static final Instant RECEIVED_AT = Instant.parse("2026-09-23T08:30:00Z"); // 14:00 in India

    private final UUID userId = UUID.randomUUID();
    private final UUID accountId = UUID.randomUUID();
    private final UUID cardId = UUID.randomUUID();

    @Mock
    private AccountMatcher accountMatcher;

    @Mock
    private EmailParser emailParser;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private UnparsedEmailRepository unparsedEmailRepository;

    @InjectMocks
    private TransactionService transactionService;

    @Test
    void savesUpiPayment() {
        Transaction saved = save(upi(EntryType.DEBIT), email(RECEIVED_AT));

        assertThat(saved.getUserId()).isEqualTo(userId);
        assertThat(saved.getAccountId()).isEqualTo(accountId);
        assertThat(saved.getCardId()).isNull();
        assertThat(saved.getAmount()).isEqualByComparingTo("290.00");
        assertThat(saved.getEntryType()).isEqualTo(EntryType.DEBIT);
        assertThat(saved.getKind()).isEqualTo(TransactionType.EXPENSE);
        assertThat(saved.getCounterParty()).isEqualTo("TEST SHOP");
        assertThat(saved.getCounterPartyVpa()).isEqualTo("shop@okbank");
        assertThat(saved.getPaymentMode()).isEqualTo(PaymentMode.UPI);
        assertThat(saved.getEnteredBy()).isEqualTo(EnteredBy.EMAIL);
        assertThat(saved.getRefNo()).isEqualTo("100000000001");
        assertThat(saved.getEmailMessageId()).isEqualTo("message-1");
        verify(unparsedEmailRepository, never()).save(any());
    }

    @Test
    void savesCardPayment() {
        Transaction saved = save(card(Source.CREDIT_CARD, EntryType.DEBIT), email(RECEIVED_AT));

        assertThat(saved.getAccountId()).isEqualTo(accountId);
        assertThat(saved.getCardId()).isEqualTo(cardId);
        assertThat(saved.getPaymentMode()).isEqualTo(PaymentMode.CARD);
        assertThat(saved.getRefNo()).isNull();
        // No reference number, so there is nothing to look up
        verify(transactionRepository, never()).existsByAccountIdAndRefNoAndEntryType(any(), any(), any());
    }

    @ParameterizedTest
    @CsvSource({
            "ACCOUNT, DEBIT, EXPENSE",
            "DEBIT_CARD, DEBIT, EXPENSE",
            "CREDIT_CARD, DEBIT, EXPENSE",
            "ACCOUNT, CREDIT, INCOME",
            "CREDIT_CARD, CREDIT, REFUND"
    })
    void setsDefaultKind(Source source, EntryType entryType, TransactionType kind) {
        ParsedTransaction parsed = source == Source.ACCOUNT ? upi(entryType) : card(source, entryType);

        assertThat(save(parsed, email(RECEIVED_AT)).getKind()).isEqualTo(kind);
    }

    @Test
    void usesTimeFromCardEmail() {
        Transaction saved = save(card(Source.DEBIT_CARD, EntryType.DEBIT), email(RECEIVED_AT));

        assertThat(saved.getTxnTime()).isEqualTo("2026-09-23T15:43:53Z"); // 21:13:53 in India
    }

    @ParameterizedTest
    @CsvSource({
            // Received the same day in India: use the received time
            "2026-09-23T08:30:00Z, 2026-09-23T08:30:00Z",
            // 01:30 on 23 Sep in India, still 22 Sep in UTC
            "2026-09-22T20:00:00Z, 2026-09-22T20:00:00Z",
            // Received on 24 Sep in India: use the start of 23 Sep
            "2026-09-23T20:00:00Z, 2026-09-22T18:30:00Z"
    })
    void setsTimeWhenEmailHasOnlyDate(Instant receivedAt, Instant expected) {
        assertThat(save(upi(EntryType.DEBIT), email(receivedAt)).getTxnTime()).isEqualTo(expected);
    }

    @Test
    void skipsEmailAlreadySaved() {
        when(transactionRepository.existsByUserIdAndEmailMessageId(userId, "message-1")).thenReturn(true);

        transactionService.saveEmail(userId, email(RECEIVED_AT));

        verifyNoInteractions(emailParser);
        assertNothingSaved();
    }

    @Test
    void skipsEmailAlreadyInReview() {
        when(unparsedEmailRepository.existsByUserIdAndEmailMessageId(userId, "message-1")).thenReturn(true);

        transactionService.saveEmail(userId, email(RECEIVED_AT));

        verifyNoInteractions(emailParser);
        assertNothingSaved();
    }

    @Test
    void skipsBankReferenceAlreadySaved() {
        ParsedTransaction parsed = upi(EntryType.DEBIT);
        when(emailParser.parseHtml(HTML)).thenReturn(Optional.of(parsed));
        when(accountMatcher.match(userId, "HDFC", parsed.source(), parsed.last4()))
                .thenReturn(Optional.of(new AccountMatch(accountId, null)));
        when(transactionRepository.existsByAccountIdAndRefNoAndEntryType(accountId, "100000000001", EntryType.DEBIT))
                .thenReturn(true);

        transactionService.saveEmail(userId, email(RECEIVED_AT));

        assertNothingSaved();
    }

    @Test
    void sendsUnreadableEmailToReview() {
        when(emailParser.parseHtml(HTML)).thenReturn(Optional.empty());

        transactionService.saveEmail(userId, email(RECEIVED_AT));

        assertSentToReview(UnparsedReason.NO_TEMPLATE);
        verifyNoInteractions(accountMatcher);
    }

    @Test
    void sendsUnknownAccountToReview() {
        ParsedTransaction parsed = upi(EntryType.DEBIT);
        when(emailParser.parseHtml(HTML)).thenReturn(Optional.of(parsed));
        when(accountMatcher.match(userId, "HDFC", parsed.source(), parsed.last4())).thenReturn(Optional.empty());

        transactionService.saveEmail(userId, email(RECEIVED_AT));

        assertSentToReview(UnparsedReason.UNKNOWN_ACCOUNT);
    }

    private Transaction save(ParsedTransaction parsed, BankEmail email) {
        UUID matchedCardId = parsed.source() == Source.ACCOUNT ? null : cardId;
        when(emailParser.parseHtml(HTML)).thenReturn(Optional.of(parsed));
        when(accountMatcher.match(userId, "HDFC", parsed.source(), parsed.last4()))
                .thenReturn(Optional.of(new AccountMatch(accountId, matchedCardId)));
        when(transactionRepository.save(any(Transaction.class))).then(returnsFirstArg());

        transactionService.saveEmail(userId, email);

        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());
        return captor.getValue();
    }

    private void assertSentToReview(UnparsedReason reason) {
        ArgumentCaptor<UnparsedEmail> captor = ArgumentCaptor.forClass(UnparsedEmail.class);
        verify(unparsedEmailRepository).save(captor.capture());
        verify(transactionRepository, never()).save(any());

        UnparsedEmail review = captor.getValue();
        assertThat(review.getUserId()).isEqualTo(userId);
        assertThat(review.getEmailMessageId()).isEqualTo("message-1");
        assertThat(review.getSender()).isEqualTo("alerts@bank.test");
        assertThat(review.getSubject()).isEqualTo("Transaction alert");
        assertThat(review.getReceivedAt()).isEqualTo(RECEIVED_AT);
        assertThat(review.getReason()).isEqualTo(reason);
        assertThat(review.getStatus()).isEqualTo(ReviewStatus.PENDING);
    }

    private void assertNothingSaved() {
        verify(transactionRepository, never()).save(any());
        verify(unparsedEmailRepository, never()).save(any());
    }

    private static BankEmail email(Instant receivedAt) {
        return new BankEmail("message-1", "alerts@bank.test", "Transaction alert", receivedAt, HTML);
    }

    private static ParsedTransaction upi(EntryType entryType) {
        return new ParsedTransaction(Source.ACCOUNT, entryType, PaymentMode.UPI, "1234", new BigDecimal("290.00"),
                "TEST SHOP", "shop@okbank", LocalDate.of(2026, 9, 23), null, "100000000001");
    }

    private static ParsedTransaction card(Source source, EntryType entryType) {
        return new ParsedTransaction(source, entryType, PaymentMode.CARD, "5678", new BigDecimal("336.00"),
                "TEST SHOP", null, LocalDate.of(2026, 9, 23), LocalTime.of(21, 13, 53), null);
    }
}

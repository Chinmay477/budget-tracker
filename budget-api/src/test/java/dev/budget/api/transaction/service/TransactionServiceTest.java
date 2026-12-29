package dev.budget.api.transaction.service;

import dev.budget.api.account.entity.Account;
import dev.budget.api.account.service.AccountService;
import dev.budget.api.card.dto.CardInfo;
import dev.budget.api.card.entity.Card;
import dev.budget.api.card.enums.CardType;
import dev.budget.api.card.service.CardService;
import dev.budget.api.error.FieldErrorException;
import dev.budget.api.transaction.dto.AccountMatch;
import dev.budget.api.transaction.dto.BankEmail;
import dev.budget.api.transaction.dto.ChangeKindRequest;
import dev.budget.api.transaction.dto.CreateTransactionRequest;
import dev.budget.api.transaction.dto.TransactionListResponse;
import dev.budget.api.transaction.dto.TransactionResponse;
import dev.budget.api.transaction.dto.TransactionWithCard;
import dev.budget.api.transaction.entity.Transaction;
import dev.budget.api.transaction.entity.UnparsedEmail;
import dev.budget.api.transaction.enums.EnteredBy;
import dev.budget.api.transaction.enums.ReviewStatus;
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
import dev.budget.parser.dto.enums.EntryType;
import dev.budget.parser.dto.enums.PaymentMode;
import dev.budget.parser.dto.enums.Source;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.SliceImpl;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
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
    private static final Instant NOW = Instant.parse("2026-12-24T04:30:00Z");

    private final UUID userId = UUID.randomUUID();
    private final UUID accountId = UUID.randomUUID();
    private final UUID cardId = UUID.randomUUID();
    private final UUID transactionId = UUID.randomUUID();

    @Mock
    private AccountMatcher accountMatcher;

    @Mock
    private EmailParser emailParser;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private UnparsedEmailRepository unparsedEmailRepository;

    @Mock
    private AccountService accountService;

    @Mock
    private UserService userService;

    @Mock
    private CardService cardService;

    @Mock
    private CardValidator cardValidator;

    @Mock
    private Clock clock;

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

        transactionService.saveEmail(userId, email(RECEIVED_AT), Instant.EPOCH);

        verifyNoInteractions(emailParser);
        assertNothingSaved();
    }

    @Test
    void skipsEmailAlreadyInReview() {
        when(unparsedEmailRepository.existsByUserIdAndEmailMessageId(userId, "message-1")).thenReturn(true);

        transactionService.saveEmail(userId, email(RECEIVED_AT), Instant.EPOCH);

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

        transactionService.saveEmail(userId, email(RECEIVED_AT), Instant.EPOCH);

        assertNothingSaved();
    }

    @Test
    void skipsTransactionBeforeStartTime() {
        when(emailParser.parseHtml(HTML)).thenReturn(Optional.of(card(Source.DEBIT_CARD, EntryType.DEBIT)));

        // The email came after the start time, but the card was used at 15:43:53
        boolean saved = transactionService.saveEmail(userId, email(Instant.parse("2026-09-25T04:30:00Z")),
                Instant.parse("2026-09-23T15:43:54Z"));

        assertThat(saved).isFalse();
        verifyNoInteractions(accountMatcher);
        assertNothingSaved();
    }

    @Test
    void savesTransactionAtStartTime() {
        ParsedTransaction parsed = card(Source.DEBIT_CARD, EntryType.DEBIT);
        when(emailParser.parseHtml(HTML)).thenReturn(Optional.of(parsed));
        when(accountMatcher.match(userId, "HDFC", parsed.source(), parsed.last4()))
                .thenReturn(Optional.of(new AccountMatch(accountId, cardId)));
        when(transactionRepository.save(any(Transaction.class))).then(returnsFirstArg());

        boolean saved = transactionService.saveEmail(userId, email(RECEIVED_AT),
                Instant.parse("2026-09-23T15:43:53Z"));

        assertThat(saved).isTrue();
    }

    @Test
    void doesNotReportReviewedEmailAsSaved() {
        when(emailParser.parseHtml(HTML)).thenReturn(Optional.empty());

        assertThat(transactionService.saveEmail(userId, email(RECEIVED_AT), Instant.EPOCH)).isFalse();
    }

    @Test
    void sendsUnreadableEmailToReview() {
        when(emailParser.parseHtml(HTML)).thenReturn(Optional.empty());

        transactionService.saveEmail(userId, email(RECEIVED_AT), Instant.EPOCH);

        assertSentToReview(UnparsedReason.NO_TEMPLATE);
        verifyNoInteractions(accountMatcher);
    }

    @Test
    void sendsUnknownAccountToReview() {
        ParsedTransaction parsed = upi(EntryType.DEBIT);
        when(emailParser.parseHtml(HTML)).thenReturn(Optional.of(parsed));
        when(accountMatcher.match(userId, "HDFC", parsed.source(), parsed.last4())).thenReturn(Optional.empty());

        transactionService.saveEmail(userId, email(RECEIVED_AT), Instant.EPOCH);

        assertSentToReview(UnparsedReason.UNKNOWN_ACCOUNT);
    }

    @ParameterizedTest
    @CsvSource({"INCOME, CREDIT", "SAVING, DEBIT"})
    void createsTransactionByHand(TransactionType kind, EntryType entryType) {
        givenAccount();
        when(clock.instant()).thenReturn(NOW);
        when(transactionRepository.save(any(Transaction.class))).then(returnsFirstArg());

        TransactionResponse response = transactionService.createTransaction(accountId, request(kind, NOW, null));

        Transaction saved = savedTransaction();
        assertThat(saved.getUserId()).isEqualTo(userId);
        assertThat(saved.getAccountId()).isEqualTo(accountId);
        assertThat(saved.getCardId()).isNull();
        assertThat(saved.getAmount()).isEqualByComparingTo("500.00");
        assertThat(saved.getEntryType()).isEqualTo(entryType);
        assertThat(saved.getKind()).isEqualTo(kind);
        assertThat(saved.getTxnTime()).isEqualTo(NOW);
        assertThat(saved.getCounterParty()).isEqualTo("Test");
        assertThat(saved.getPaymentMode()).isEqualTo(PaymentMode.NEFT);
        assertThat(saved.getNote()).isEqualTo("My note");
        assertThat(saved.getEnteredBy()).isEqualTo(EnteredBy.MANUAL);
        assertThat(response).isEqualTo(TransactionResponse.from(saved, null));
    }

    @Test
    void createsTransactionWithCard() {
        Card credit = card(CardType.CREDIT);
        givenAccount();
        when(clock.instant()).thenReturn(NOW);
        when(cardValidator.validate(accountId, TransactionType.EXPENSE, cardId)).thenReturn(credit);
        when(transactionRepository.save(any(Transaction.class))).then(returnsFirstArg());

        TransactionResponse response = transactionService.createTransaction(accountId,
                request(TransactionType.EXPENSE, NOW, cardId));

        assertThat(savedTransaction().getCardId()).isEqualTo(cardId);
        assertThat(response.card()).isEqualTo(new CardInfo(cardId, CardType.CREDIT, "My card", "5678"));
        assertThat(response.onCreditCard()).isTrue();
    }

    @Test
    void allowsTimeTwoMinutesAhead() {
        givenAccount();
        when(clock.instant()).thenReturn(NOW);
        when(transactionRepository.save(any(Transaction.class))).then(returnsFirstArg());
        Instant txnTime = NOW.plusSeconds(120);

        transactionService.createTransaction(accountId, request(TransactionType.INCOME, txnTime, null));

        assertThat(savedTransaction().getTxnTime()).isEqualTo(txnTime);
    }

    @Test
    void rejectsTimeInFuture() {
        givenAccount();
        when(clock.instant()).thenReturn(NOW);

        assertFieldError("txnTime", "must not be in the future", () -> transactionService.createTransaction(accountId,
                request(TransactionType.INCOME, NOW.plusSeconds(121), null)));
        assertNothingSaved();
    }

    @Test
    void doesNotCreateTransactionWithWrongCard() {
        FieldErrorException wrongCard = new FieldErrorException(HttpStatus.BAD_REQUEST, "cardId", "Wrong card");
        givenAccount();
        when(clock.instant()).thenReturn(NOW);
        when(cardValidator.validate(accountId, TransactionType.EXPENSE, cardId)).thenThrow(wrongCard);

        assertThatThrownBy(() -> transactionService.createTransaction(accountId,
                request(TransactionType.EXPENSE, NOW, cardId))).isSameAs(wrongCard);
        assertNothingSaved();
    }

    @Test
    void doesNotCreateTransactionForUnknownAccount() {
        ResponseStatusException notFound = new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
        when(accountService.getAccount(accountId)).thenThrow(notFound);

        assertThatThrownBy(() -> transactionService.createTransaction(accountId,
                request(TransactionType.INCOME, NOW, null))).isSameAs(notFound);
        assertNothingSaved();
    }

    @ParameterizedTest
    @CsvSource({"ALL, ", "ACCOUNT, false", "CREDIT_CARD, true"})
    void listsTransactions(TransactionSource source, Boolean onCreditCard) {
        PageRequest page = PageRequest.of(2, 4);
        Transaction bought = transaction(TransactionType.EXPENSE, cardId);
        Transaction salary = transaction(TransactionType.INCOME, null);
        Card credit = card(CardType.CREDIT);
        when(transactionRepository.search(userId, accountId, cardId, onCreditCard, page)).thenReturn(new SliceImpl<>(
                List.of(new TransactionWithCard(bought, credit), new TransactionWithCard(salary, null)), page, true));

        TransactionListResponse response =
                transactionService.getTransactions(userId, source, accountId, cardId, 2, 4);

        assertThat(response.items()).containsExactly(
                TransactionResponse.from(bought, credit), TransactionResponse.from(salary, null));
        assertThat(response.hasNext()).isTrue();
    }

    @Test
    void knowsLastPage() {
        PageRequest page = PageRequest.of(0, 50);
        when(transactionRepository.search(userId, null, null, null, page))
                .thenReturn(new SliceImpl<>(List.of(), page, false));

        TransactionListResponse response =
                transactionService.getTransactions(userId, TransactionSource.ALL, null, null, 0, 50);

        assertThat(response.items()).isEmpty();
        assertThat(response.hasNext()).isFalse();
    }

    @Test
    void rejectsListOfUnknownUser() {
        ResponseStatusException notFound = new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        when(userService.getUser(userId)).thenThrow(notFound);

        assertThatThrownBy(() -> transactionService.getTransactions(userId, TransactionSource.ALL, null, null, 0, 50))
                .isSameAs(notFound);
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void changesExpenseToCardBill() {
        Transaction txn = givenTransaction(TransactionType.EXPENSE, null);
        Card credit = card(CardType.CREDIT);
        when(cardValidator.validate(accountId, TransactionType.CARD_PAYMENT, cardId)).thenReturn(credit);

        TransactionResponse response = changeKind(TransactionType.CARD_PAYMENT, cardId);

        assertKindAndCard(txn, TransactionType.CARD_PAYMENT, cardId);
        assertThat(response).isEqualTo(TransactionResponse.from(txn, credit));
        assertThat(response.onCreditCard()).isFalse();
    }

    @Test
    void changesCardOfCardBill() {
        Transaction txn = givenTransaction(TransactionType.CARD_PAYMENT, card(CardType.CREDIT));
        Card other = new Card(accountId, CardType.CREDIT, "Other card", "9999");
        UUID otherId = UUID.randomUUID();
        ReflectionTestUtils.setField(other, "id", otherId);
        when(cardValidator.validate(accountId, TransactionType.CARD_PAYMENT, otherId)).thenReturn(other);

        changeKind(TransactionType.CARD_PAYMENT, otherId);

        assertKindAndCard(txn, TransactionType.CARD_PAYMENT, otherId);
    }

    @Test
    void removesCardWhenNoLongerCardBill() {
        // If the card stayed, the expense would count as credit card spending
        Transaction txn = givenTransaction(TransactionType.CARD_PAYMENT, card(CardType.CREDIT));

        TransactionResponse response = changeKind(TransactionType.EXPENSE, null);

        assertKindAndCard(txn, TransactionType.EXPENSE, null);
        assertThat(response.card()).isNull();
        assertThat(response.onCreditCard()).isFalse();
    }

    @Test
    void keepsDebitCardWhenKindChanges() {
        Transaction txn = givenTransaction(TransactionType.EXPENSE, card(CardType.DEBIT));

        TransactionResponse response = changeKind(TransactionType.SAVING, null);

        assertKindAndCard(txn, TransactionType.SAVING, cardId);
        assertThat(response.card().id()).isEqualTo(cardId);
    }

    @Test
    void rejectsKindThatIsNotAllowed() {
        Transaction txn = givenTransaction(TransactionType.EXPENSE, card(CardType.CREDIT));

        assertFieldError("kind", "Not allowed for this transaction",
                () -> changeKind(TransactionType.CARD_PAYMENT, cardId));
        assertKindAndCard(txn, TransactionType.EXPENSE, cardId);
    }

    @Test
    void rejectsCardWhenNotCardBill() {
        Transaction txn = givenTransaction(TransactionType.EXPENSE, null);

        assertFieldError("cardId", "Only allowed for a card bill", () -> changeKind(TransactionType.SAVING, cardId));
        assertKindAndCard(txn, TransactionType.EXPENSE, null);
    }

    @Test
    void doesNotChangeKindWithWrongCard() {
        FieldErrorException wrongCard = new FieldErrorException(HttpStatus.BAD_REQUEST, "cardId", "Wrong card");
        Transaction txn = givenTransaction(TransactionType.EXPENSE, null);
        when(cardValidator.validate(accountId, TransactionType.CARD_PAYMENT, cardId)).thenThrow(wrongCard);

        assertThatThrownBy(() -> changeKind(TransactionType.CARD_PAYMENT, cardId)).isSameAs(wrongCard);
        assertKindAndCard(txn, TransactionType.EXPENSE, null);
    }

    @Test
    void rejectsUnknownTransaction() {
        when(transactionRepository.findById(transactionId)).thenReturn(Optional.empty());

        ResponseStatusException ex = catchThrowableOfType(ResponseStatusException.class,
                () -> changeKind(TransactionType.EXPENSE, null));

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(ex.getReason()).isEqualTo("Transaction not found");
    }

    private void givenAccount() {
        when(accountService.getAccount(accountId)).thenReturn(new Account(userId, "HDFC", "Salary", "1234"));
    }

    private Transaction givenTransaction(TransactionType kind, Card card) {
        Transaction txn = transaction(kind, card == null ? null : cardId);
        when(transactionRepository.findById(transactionId)).thenReturn(Optional.of(txn));
        if (card != null) {
            when(cardService.getCard(cardId)).thenReturn(card);
        }
        return txn;
    }

    private TransactionResponse changeKind(TransactionType kind, UUID newCardId) {
        return transactionService.changeKind(transactionId, new ChangeKindRequest(kind, newCardId));
    }

    private void assertKindAndCard(Transaction txn, TransactionType kind, UUID expectedCardId) {
        assertThat(txn.getKind()).isEqualTo(kind);
        assertThat(txn.getCardId()).isEqualTo(expectedCardId);
    }

    private void assertFieldError(String field, String message, ThrowingCallable call) {
        FieldErrorException ex = catchThrowableOfType(FieldErrorException.class, call);

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ex.getBody().getProperties()).containsEntry("errors", Map.of(field, message));
    }

    private Transaction savedTransaction() {
        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());
        return captor.getValue();
    }

    private Transaction transaction(TransactionType kind, UUID txnCardId) {
        return Transaction.builder().id(UUID.randomUUID()).userId(userId).accountId(accountId).cardId(txnCardId)
                .kind(kind).entryType(TransactionUtils.entryType(kind)).build();
    }

    private Card card(CardType cardType) {
        Card card = new Card(accountId, cardType, "My card", "5678");
        ReflectionTestUtils.setField(card, "id", cardId);
        return card;
    }

    private static CreateTransactionRequest request(TransactionType kind, Instant txnTime, UUID cardId) {
        return new CreateTransactionRequest(kind, new BigDecimal("500.00"), txnTime, "Test", cardId,
                PaymentMode.NEFT, "My note");
    }

    private Transaction save(ParsedTransaction parsed, BankEmail email) {
        UUID matchedCardId = parsed.source() == Source.ACCOUNT ? null : cardId;
        when(emailParser.parseHtml(HTML)).thenReturn(Optional.of(parsed));
        when(accountMatcher.match(userId, "HDFC", parsed.source(), parsed.last4()))
                .thenReturn(Optional.of(new AccountMatch(accountId, matchedCardId)));
        when(transactionRepository.save(any(Transaction.class))).then(returnsFirstArg());

        transactionService.saveEmail(userId, email, Instant.EPOCH);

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

package dev.budget.api.balance.calculator;

import dev.budget.api.balance.dto.AccountBalance;
import dev.budget.api.balance.dto.BalancesResponse;
import dev.budget.api.balance.dto.CardBalance;
import dev.budget.api.balance.dto.LastSpend;
import dev.budget.api.balance.entity.Balance;
import dev.budget.api.balance.repository.BalanceRepository;
import dev.budget.api.card.entity.Card;
import dev.budget.api.card.enums.CardType;
import dev.budget.api.card.service.CardService;
import dev.budget.api.transaction.entity.Transaction;
import dev.budget.api.transaction.service.TransactionTotalsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The sums themselves are SQL queries in TransactionRepository, so they are not covered here.
 */
@ExtendWith(MockitoExtension.class)
class BalanceCalculatorTest {

    // 00:30 on 1 January in India, still 31 December in UTC
    private static final Instant NOW = Instant.parse("2026-12-31T19:00:00Z");
    private static final Instant MONTH_START = Instant.parse("2026-12-31T18:30:00Z");
    private static final Instant BANK_TYPED_AT = Instant.parse("2026-12-30T04:30:00Z");
    private static final Instant DUE_TYPED_AT = Instant.parse("2026-12-20T04:30:00Z");

    private final UUID accountId = UUID.randomUUID();
    private final Card debit = card(CardType.DEBIT);
    private final Card credit = card(CardType.CREDIT);

    @Mock
    private BalanceRepository balanceRepository;

    @Mock
    private CardService cardService;

    @Mock
    private TransactionTotalsService transactionTotals;

    private BalanceCalculator balanceCalculator;

    @BeforeEach
    void setUp() {
        balanceCalculator = new BalanceCalculator(balanceRepository, cardService, transactionTotals,
                Clock.fixed(NOW, ZoneId.of("Asia/Kolkata")));
        // Lenient because tests without cards don't need it
        lenient().when(transactionTotals.cardSpending(any(), any())).thenReturn(BigDecimal.ZERO);
    }

    @Test
    void addsTransactionsAfterTypedBalance() {
        givenBankBalance("1000", "-200");

        AccountBalance balance = balanceCalculator.accountBalance(accountId);

        assertThat(balance.accountId()).isEqualTo(accountId);
        assertThat(balance.bankBalance()).isEqualByComparingTo("800");
        assertThat(balance.balanceEnteredAt()).isEqualTo(BANK_TYPED_AT);
        assertThat(balance.cardDue()).isEqualByComparingTo("0");
        assertThat(balance.leftAfterCards()).isEqualByComparingTo("800");
        assertThat(balance.cards()).isEmpty();
    }

    @Test
    void addsSpendingAfterTypedDue() {
        givenBankBalance("20000", "0");
        givenCardDue("29000", "1000");

        AccountBalance balance = balanceCalculator.accountBalance(accountId);

        // The due counts from its own time, not from the time of the bank balance
        verify(transactionTotals).cardDueChange(credit.getId(), DUE_TYPED_AT);
        assertThat(balance.cards().getFirst().due()).isEqualByComparingTo("30000");
        assertThat(balance.cardDue()).isEqualByComparingTo("30000");
        assertThat(balance.bankBalance()).isEqualByComparingTo("20000");
        assertThat(balance.leftAfterCards()).isEqualByComparingTo("-10000");
    }

    @Test
    void startsDueFromZeroWhenNoneWasTyped() {
        when(cardService.getCards(accountId)).thenReturn(List.of(credit));
        when(balanceRepository.findFirstByCardIdOrderByAsOfDesc(credit.getId())).thenReturn(Optional.empty());
        when(transactionTotals.cardDueChange(credit.getId(), Instant.EPOCH)).thenReturn(new BigDecimal("185"));

        AccountBalance balance = balanceCalculator.accountBalance(accountId);

        assertThat(balance.cards().getFirst().due()).isEqualByComparingTo("185");
        assertThat(balance.cardDue()).isEqualByComparingTo("185");
    }

    @Test
    void bankBalanceIsUnknownWhenNoneWasTyped() {
        givenCardDue("500", "0");
        when(balanceRepository.findFirstByAccountIdAndCardIdIsNullOrderByAsOfDesc(accountId))
                .thenReturn(Optional.empty());

        AccountBalance balance = balanceCalculator.accountBalance(accountId);

        assertThat(balance.bankBalance()).isNull();
        assertThat(balance.balanceEnteredAt()).isNull();
        assertThat(balance.leftAfterCards()).isNull();
        assertThat(balance.cardDue()).isEqualByComparingTo("500");
        verify(transactionTotals, never()).accountChange(any(), any());
    }

    @Test
    void debitCardHasNoDue() {
        when(cardService.getCards(accountId)).thenReturn(List.of(debit));

        AccountBalance balance = balanceCalculator.accountBalance(accountId);

        CardBalance card = balance.cards().getFirst();
        assertThat(card.cardId()).isEqualTo(debit.getId());
        assertThat(card.cardType()).isEqualTo(CardType.DEBIT);
        assertThat(card.due()).isNull();
        assertThat(balance.cardDue()).isEqualByComparingTo("0");
        verify(transactionTotals, never()).cardDueChange(any(), any());
    }

    @Test
    void showsSpendingOfThisMonthInIndia() {
        Transaction lastSpend = Transaction.builder()
                .counterParty("Swiggy").amount(new BigDecimal("185.00")).txnTime(NOW).build();
        when(cardService.getCards(accountId)).thenReturn(List.of(debit));
        when(transactionTotals.cardSpending(debit.getId(), MONTH_START)).thenReturn(new BigDecimal("450"));
        when(transactionTotals.lastSpend(debit.getId())).thenReturn(Optional.of(lastSpend));

        CardBalance card = balanceCalculator.accountBalance(accountId).cards().getFirst();

        assertThat(card.spentThisMonth()).isEqualByComparingTo("450");
        assertThat(card.lastSpend()).isEqualTo(new LastSpend("Swiggy", new BigDecimal("185.00"), NOW));
    }

    @Test
    void hasNoLastSpendForUnusedCard() {
        when(cardService.getCards(accountId)).thenReturn(List.of(debit));
        when(transactionTotals.lastSpend(debit.getId())).thenReturn(Optional.empty());

        assertThat(balanceCalculator.accountBalance(accountId).cards().getFirst().lastSpend()).isNull();
    }

    @Test
    void addsAccountsTogether() {
        List<AccountBalance> accounts = List.of(account("1000", "300", "700"), account("500", "-20", "520"));

        assertTotal(balanceCalculator.total(accounts), "1500", "280", "1220");
        assertThat(balanceCalculator.total(accounts).accounts()).isEqualTo(accounts);
    }

    @Test
    void leavesOutAccountWithoutTypedBalance() {
        // Its card due still counts in cardDue, but not in leftAfterCards
        assertTotal(balanceCalculator.total(List.of(account("1000", "300", "700"), account(null, "100", null))),
                "1000", "400", "700");
    }

    @Test
    void totalIsUnknownWhenNoBalanceWasTyped() {
        BalancesResponse total = balanceCalculator.total(List.of(account(null, "100", null)));

        assertThat(total.bankBalance()).isNull();
        assertThat(total.leftAfterCards()).isNull();
        assertThat(total.cardDue()).isEqualByComparingTo("100");
    }

    @Test
    void totalIsUnknownWithoutAccounts() {
        BalancesResponse total = balanceCalculator.total(List.of());

        assertThat(total.bankBalance()).isNull();
        assertThat(total.leftAfterCards()).isNull();
        assertThat(total.cardDue()).isEqualByComparingTo("0");
        assertThat(total.accounts()).isEmpty();
    }

    private void givenBankBalance(String typed, String change) {
        when(balanceRepository.findFirstByAccountIdAndCardIdIsNullOrderByAsOfDesc(accountId))
                .thenReturn(Optional.of(new Balance(accountId, null, new BigDecimal(typed), BANK_TYPED_AT)));
        when(transactionTotals.accountChange(accountId, BANK_TYPED_AT)).thenReturn(new BigDecimal(change));
    }

    private void givenCardDue(String typed, String change) {
        when(cardService.getCards(accountId)).thenReturn(List.of(credit));
        when(balanceRepository.findFirstByCardIdOrderByAsOfDesc(credit.getId())).thenReturn(
                Optional.of(new Balance(accountId, credit.getId(), new BigDecimal(typed), DUE_TYPED_AT)));
        when(transactionTotals.cardDueChange(credit.getId(), DUE_TYPED_AT)).thenReturn(new BigDecimal(change));
    }

    private void assertTotal(BalancesResponse total, String bankBalance, String cardDue, String leftAfterCards) {
        assertThat(total.bankBalance()).isEqualByComparingTo(bankBalance);
        assertThat(total.cardDue()).isEqualByComparingTo(cardDue);
        assertThat(total.leftAfterCards()).isEqualByComparingTo(leftAfterCards);
    }

    private static AccountBalance account(String bankBalance, String cardDue, String leftAfterCards) {
        return new AccountBalance(UUID.randomUUID(), amount(bankBalance), bankBalance == null ? null : BANK_TYPED_AT,
                amount(cardDue), amount(leftAfterCards), List.of());
    }

    private static BigDecimal amount(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    private Card card(CardType cardType) {
        Card card = new Card(accountId, cardType, "My card", "1234");
        ReflectionTestUtils.setField(card, "id", UUID.randomUUID());
        return card;
    }
}

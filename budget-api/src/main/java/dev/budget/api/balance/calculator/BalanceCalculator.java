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
import dev.budget.api.transaction.service.TransactionTotalsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Works out current balances: the last amount the user typed, plus or minus every transaction after it.
 */
@Component
@RequiredArgsConstructor
public class BalanceCalculator {

    private final BalanceRepository balanceRepository;
    private final CardService cardService;
    private final TransactionTotalsService transactionTotals;
    private final Clock clock;

    /**
     * Calculates the balance for a specific account, including bank balance, card dues, and other relevant information.
     *
     * @param accountId the UUID of the account
     * @return an AccountBalance object containing the calculated balances and related information
     */
    public AccountBalance accountBalance(UUID accountId) {
        // Get all cards for the account and calculate their balances
        List<CardBalance> cards = cardService.getCards(accountId).stream().map(this::cardBalance).toList();
        // Calculate the total due amount for all cards
        BigDecimal cardDue = sum(cards.stream().map(CardBalance::due));

        // Get the last typed balance for the account (if any) and calculate the bank balance accordingly
        Optional<Balance> typed = balanceRepository.findFirstByAccountIdAndCardIdIsNullOrderByAsOfDesc(accountId);
        // If no typed balance exists, return an AccountBalance with null bank balance and asOf, but include card dues and card balances
        if (typed.isEmpty()) {
            return new AccountBalance(accountId, null, null, cardDue, null, cards);
        }

        Instant asOf = typed.get().getAsOf();
        // Calculate the bank balance by adding the last typed amount to the net change in account transactions since that time
        BigDecimal bankBalance = typed.get().getAmount().add(transactionTotals.accountChange(accountId, asOf));
        return new AccountBalance(accountId, bankBalance, asOf, cardDue, bankBalance.subtract(cardDue), cards);
    }


    /**
     * Calculates the total balances across multiple accounts, including bank balances, card dues, and other relevant information.
     *
     * @param accounts a list of AccountBalance objects representing individual account balances
     * @return a BalancesResponse object containing the total calculated balances and related information
     */
    public BalancesResponse total(List<AccountBalance> accounts) {

        // Calculate the total due amount for all cards across the accounts
        BigDecimal cardDue = sum(accounts.stream().map(AccountBalance::cardDue));

        // If all accounts have null bank balances, return a BalancesResponse with null bank balance and leftAfterCards,
        // but include card dues and account balances
        if (accounts.stream().allMatch(account -> account.bankBalance() == null)) {
            return new BalancesResponse(null, cardDue, null, accounts);
        }
        return new BalancesResponse(
                sum(accounts.stream().map(AccountBalance::bankBalance)),
                cardDue,
                sum(accounts.stream().map(AccountBalance::leftAfterCards)),
                accounts);
    }


    /**
     * Calculates the balance for a specific card, including due amounts, spending totals, and last spend information.
     *
     * @param card the Card object for which the balance is to be calculated
     * @return a CardBalance object containing the calculated balance and related information for the card
     */
    private CardBalance cardBalance(Card card) {
        // Get the card ID and calculate the start of the current month for spending calculations
        UUID cardId = card.getId();
        Instant monthStart = LocalDate.now(clock).withDayOfMonth(1).atStartOfDay(clock.getZone()).toInstant();

        // Calculate the due amount for credit cards and spending totals for all cards, along with last spend information
        return new CardBalance(cardId, card.getType(),
                card.getType() == CardType.CREDIT ? cardDue(cardId) : null,
                transactionTotals.cardSpending(cardId, monthStart),
                transactionTotals.lastSpend(cardId).map(LastSpend::from).orElse(null));
    }


    /**
     * Calculates the due amount for a specific card based on the last recorded balance and subsequent transactions.
     *
     * @param cardId the UUID of the card
     * @return the calculated due amount for the card
     */
    private BigDecimal cardDue(UUID cardId) {
        // Get the last recorded balance for the card (if any) and calculate the due amount accordingly
        Optional<Balance> typed = balanceRepository.findFirstByCardIdOrderByAsOfDesc(cardId);
        BigDecimal start = typed.map(Balance::getAmount).orElse(BigDecimal.ZERO);
        Instant after = typed.map(Balance::getAsOf).orElse(Instant.EPOCH);
        return start.add(transactionTotals.cardDueChange(cardId, after));
    }


    /**
     * Sums a stream of BigDecimal amounts, filtering out null values and returning the total.
     *
     * @param amounts a Stream of BigDecimal amounts to be summed
     * @return the total sum of the amounts, or BigDecimal. ZERO if all amounts are null
     */
    private static BigDecimal sum(Stream<BigDecimal> amounts) {
        return amounts.filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}

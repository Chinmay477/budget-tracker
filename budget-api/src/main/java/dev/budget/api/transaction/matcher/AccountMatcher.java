package dev.budget.api.transaction.matcher;

import dev.budget.api.account.service.AccountService;
import dev.budget.api.card.enums.CardType;
import dev.budget.api.card.service.CardService;
import dev.budget.api.transaction.dto.AccountMatch;
import dev.budget.parser.dto.enums.Source;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * Finds the account or card that the last 4 digits in an email belong to.
 */
@Component
@RequiredArgsConstructor
public class AccountMatcher {

    private final AccountService accountService;
    private final CardService cardService;

    /**
     * Matches an account or card based on the provided user ID, bank code, source, and last 4 digits.
     *
     * @param userId   the UUID of the user
     * @param bankCode the code of the bank
     * @param source   the source type (ACCOUNT, DEBIT_CARD, CREDIT_CARD)
     * @param last4    the last 4 digits of the account or card number
     * @return an Optional containing an AccountMatch if a match is found, or empty if no match is found
     */
    public Optional<AccountMatch> match(UUID userId, String bankCode, Source source, String last4) {
        return switch (source) {
            case ACCOUNT -> accountService.findAccount(userId, bankCode, last4)
                    .map(account -> new AccountMatch(account.getId(), null));
            case DEBIT_CARD -> matchCard(userId, bankCode, CardType.DEBIT, last4);
            case CREDIT_CARD -> matchCard(userId, bankCode, CardType.CREDIT, last4);
        };
    }


    /**
     * Matches a card based on the provided user ID, bank code, card type, and last 4 digits.
     *
     * @param userId   the UUID of the user
     * @param bankCode the code of the bank
     * @param cardType the type of the card (DEBIT or CREDIT)
     * @param last4    the last 4 digits of the card number
     * @return an Optional containing an AccountMatch if a match is found, or empty if no match is found
     */
    private Optional<AccountMatch> matchCard(UUID userId, String bankCode, CardType cardType, String last4) {
        return cardService.findCard(userId, bankCode, cardType, last4)
                .map(card -> new AccountMatch(card.getAccountId(), card.getId()));
    }

}

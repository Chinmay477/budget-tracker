package dev.budget.api.card.service;

import dev.budget.api.account.entity.Account;
import dev.budget.api.account.service.AccountService;
import dev.budget.api.card.enums.CardType;
import dev.budget.api.card.entity.Card;
import dev.budget.api.card.repository.CardRepository;
import dev.budget.api.error.FieldErrorException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class CardService {

    private final CardRepository cardRepository;
    private final AccountService accountService;

    /**
     * Creates a new card for the specified account.
     *
     * @param accountId The ID of the account to which the card will be associated.
     * @param cardType  The type of the card (e.g., debit, credit).
     * @param name      The name of the card.
     * @param last4     The last 4 digits of the card number.
     * @return The created Card entity.
     * @throws ResponseStatusException If the account does not exist, if the card already exists,
     *                                 or if the account already has an active debit card.
     */
    @Transactional
    public Card createCard(UUID accountId, CardType cardType, String name, String last4) {

        //Validate account, it throws an exception if the account does not exist
        accountService.getAccount(accountId);

        // Check if the card already exists for the account
        if (cardRepository.existsByAccountIdAndTypeAndLast4(accountId, cardType, last4)) {
            log.warn("Card not created: card already exists");
            throw new FieldErrorException(HttpStatus.CONFLICT, "last4", "Card already exists");
        }

        // Check if the account already has an active debit card, account can only have one active debit card at a time
        if (cardType.equals(CardType.DEBIT) && cardRepository.existsByAccountIdAndTypeAndActiveTrue(accountId, cardType)) {
            log.warn("Card not created: account already has an active debit card");
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Account already has an active debit card");
        }

        Card card = cardRepository.save(new Card(accountId, cardType, name, last4));
        log.info("Card created: {}", card.getId());
        return card;
    }


    /**
     * Retrieves all cards associated with the specified account.
     *
     * @param accountId The ID of the account for which to retrieve cards.
     * @return A list of Card entities associated with the account.
     * @throws ResponseStatusException If the account does not exist.
     */
    @Transactional(readOnly = true)
    public List<Card> getCards(UUID accountId) {
        accountService.getAccount(accountId); // 404 if the account does not exist
        return cardRepository.findByAccountIdOrderByCreatedAt(accountId);
    }


    /**
     * Retrieves a card by its ID.
     *
     * @param cardId The ID of the card to retrieve.
     * @return The Card entity with the specified ID.
     * @throws ResponseStatusException If the card does not exist.
     */
    public Card getCard(UUID cardId) {
        return cardRepository.findById(cardId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Card not found"));
    }


    /**
     * Finds a card for the specified user, bank code, card type, and last 4 digits.
     *
     * @param userId   the UUID of the user
     * @param bankCode the code of the bank
     * @param cardType the type of the card (e.g., debit, credit)
     * @param last4    the last 4 digits of the card number
     * @return an Optional containing the Card if found, or empty if not found
     */
    @Transactional(readOnly = true)
    public Optional<Card> findCard(UUID userId, String bankCode, CardType cardType, String last4) {
        List<UUID> accountIds = accountService.getAccounts(userId).stream()
                .filter(account -> account.getBankCode().equals(bankCode))
                .map(Account::getId)
                .toList();
        List<Card> cards = cardRepository.findByAccountIdInAndTypeAndLast4(accountIds, cardType, last4);
        return cards.size() == 1 ? Optional.of(cards.getFirst()) : Optional.empty();
    }


    /**
     * Updates the details of an existing card.
     *
     * @param cardId The ID of the card to update.
     * @param name   The new name for the card.
     * @param last4  The new last 4 digits of the card number.
     * @param active The new active status of the card.
     * @return The updated Card entity.
     * @throws ResponseStatusException If the card does not exist, if the updated card already exists,
     *                                 or if turning on a debit card violates account constraints.
     */
    @Transactional
    public Card updateCard(UUID cardId, String name, String last4, boolean active) {

        // Validate card existence, it throws an exception if the card does not exist
        Card card = getCard(cardId);

        // Check if the updated card already exists for the account (excluding the current card)
        if (cardRepository.existsByAccountIdAndTypeAndLast4AndIdNot(card.getAccountId(), card.getType(), last4, cardId)) {
            log.warn("Card not updated: card already exists");
            throw new FieldErrorException(HttpStatus.CONFLICT, "last4", "Card already exists");
        }

        // Check if turning on a debit card violates the constraint of having only one active debit card per account
        boolean turningOn = active && !card.isActive();
        if (turningOn && card.getType() == CardType.DEBIT
                && cardRepository.existsByAccountIdAndTypeAndActiveTrue(card.getAccountId(), CardType.DEBIT)) {
            log.warn("Card not updated: account already has an active debit card");
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Account already has an active debit card");
        }

        card.update(name, last4, active);
        log.info("Card updated: {}", cardId);
        return card;
    }

}

package dev.budget.api.transaction.validator;

import dev.budget.api.card.entity.Card;
import dev.budget.api.card.enums.CardType;
import dev.budget.api.card.service.CardService;
import dev.budget.api.error.FieldErrorException;
import dev.budget.api.transaction.enums.TransactionType;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Checks that the card of a transaction is allowed for its type and account.
 */
@Component
@RequiredArgsConstructor
public class CardValidator {

    private final CardService cardService;

    /**
     * Validates the card for the given account ID and transaction type, and returns it.
     * If the card ID is null and the transaction type is CARD_PAYMENT, it throws an error.
     * If the transaction type is INCOME or SAVING, it throws an error if a card ID is provided.
     * If the card does not belong to the account or is not a credit card for CARD_PAYMENT, it throws an error.
     *
     * @param accountId the UUID of the account
     * @param kind      the transaction type
     * @param cardId    the UUID of the card (can be null)
     * @return the found Card object or null if no card is required
     */
    public Card validate(UUID accountId, TransactionType kind, UUID cardId) {
        if (cardId == null) {
            if (kind == TransactionType.CARD_PAYMENT) {
                throw cardError("Choose the credit card that was paid");
            }
            return null;
        }
        if (kind == TransactionType.INCOME || kind == TransactionType.SAVING) {
            throw cardError("Card is not allowed for this type");
        }

        Card card = cardService.getCards(accountId).stream()
                .filter(c -> c.getId().equals(cardId))
                .findFirst()
                .orElseThrow(() -> cardError("Card does not belong to this account"));

        if (kind == TransactionType.CARD_PAYMENT && card.getType() != CardType.CREDIT) {
            throw cardError("Must be a credit card");
        }
        return card;
    }


    /**
     * Creates a FieldErrorException for card-related errors with a specific message.
     *
     * @param message the error message
     * @return a FieldErrorException with the specified message
     */
    private FieldErrorException cardError(String message) {
        return new FieldErrorException(HttpStatus.BAD_REQUEST, "cardId", message);
    }

}

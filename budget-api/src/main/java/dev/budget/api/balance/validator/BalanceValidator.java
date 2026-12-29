package dev.budget.api.balance.validator;

import dev.budget.api.balance.dto.SaveBalanceRequest;
import dev.budget.api.card.entity.Card;
import dev.budget.api.card.enums.CardType;
import dev.budget.api.card.service.CardService;
import dev.budget.api.error.FieldErrorException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class BalanceValidator {

    private final CardService cardService;

    /**
     * Validates the SaveBalanceRequest for the given account ID.
     * Ensures that at least one amount is provided (bank balance or card dues).
     * Validates that each card in the request belongs to the account and is a credit card.
     *
     * @param accountId the UUID of the account
     * @param request   the SaveBalanceRequest to validate
     * @throws ResponseStatusException if neither bank balance nor card dues are provided
     * @throws FieldErrorException     if any card does not belong to the account or is not a credit card
     */
    public void validate(UUID accountId, SaveBalanceRequest request) {

        // Check if both bank balance and card dues are missing
        if (request.bankBalance() == null && request.cards().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter at least one amount");
        }

        // Validate each card in the request
        List<Card> cards = cardService.getCards(accountId);
        for (int i = 0; i < request.cards().size(); i++) {
            UUID cardId = request.cards().get(i).cardId();
            String field = "cards[" + i + "].cardId";

            // Check if the card belongs to the account
            Card card = cards.stream()
                    .filter(c -> c.getId().equals(cardId))
                    .findFirst()
                    .orElseThrow(() -> new FieldErrorException(HttpStatus.BAD_REQUEST, field,
                            "Card does not belong to this account"));
            // Check if the card is a credit card
            if (card.getType() != CardType.CREDIT) {
                throw new FieldErrorException(HttpStatus.BAD_REQUEST, field, "Must be a credit card");
            }
        }
    }
}

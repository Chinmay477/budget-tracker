package dev.budget.api.card.service;

import dev.budget.api.account.service.AccountService;
import dev.budget.api.card.enums.CardType;
import dev.budget.api.card.entity.Card;
import dev.budget.api.card.repository.CardRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class CardService {

    private final CardRepository cardRepository;
    private final AccountService accountService;

    @Transactional
    public Card createCard(UUID accountId, CardType cardType, String name, String last4) {

        //Validate account, it throws an exception if the account does not exist
        accountService.getAccount(accountId);

        // Check if the card already exists for the account
        if (cardRepository.existsByAccountIdAndTypeAndLast4(accountId, cardType, last4)) {
            log.warn("Card not created: card already exists");
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Card already exists");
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

}

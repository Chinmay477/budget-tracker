package dev.budget.api.card.controller;

import dev.budget.api.card.dto.UpdateCardRequest;
import dev.budget.api.card.entity.Card;
import dev.budget.api.card.service.CardService;
import dev.budget.api.card.dto.CardResponse;
import dev.budget.api.card.dto.CreateCardRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class CardController {

    private final CardService cardService;

    @PostMapping("/accounts/{accountId}/cards")
    @ResponseStatus(HttpStatus.CREATED)
    public CardResponse createCard(@PathVariable UUID accountId, @Valid @RequestBody CreateCardRequest cardRequest) {
        Card card = cardService.createCard(accountId, cardRequest.cardType(), cardRequest.cardName(), cardRequest.last4());
        return CardResponse.from(card);
    }

    @GetMapping("/accounts/{accountId}/cards")
    @ResponseStatus(HttpStatus.OK)
    public List<CardResponse> getCards(@PathVariable UUID accountId) {
        return cardService.getCards(accountId).stream().map(CardResponse::from).toList();
    }

    @PutMapping("/cards/{cardId}")
    @ResponseStatus(HttpStatus.OK)
    public CardResponse updateCard(@PathVariable UUID cardId, @Valid @RequestBody UpdateCardRequest request) {
        Card card = cardService.updateCard(cardId, request.cardName(), request.last4(), request.active());
        return CardResponse.from(card);
    }

}

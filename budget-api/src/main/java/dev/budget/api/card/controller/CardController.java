package dev.budget.api.card.controller;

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
@RequestMapping("/accounts/{accountId}/cards")
@RequiredArgsConstructor
public class CardController {

    private final CardService cardService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CardResponse createCard(@PathVariable UUID accountId, @Valid @RequestBody CreateCardRequest cardRequest) {
        Card card = cardService.createCard(accountId, cardRequest.cardType(), cardRequest.cardName(), cardRequest.last4());
        return CardResponse.from(card);
    }

    @GetMapping
    public List<CardResponse> getCards(@PathVariable UUID accountId) {
        return cardService.getCards(accountId).stream().map(CardResponse::from).toList();
    }

}

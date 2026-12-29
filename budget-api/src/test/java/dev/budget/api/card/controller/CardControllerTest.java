package dev.budget.api.card.controller;

import dev.budget.api.card.entity.Card;
import dev.budget.api.card.enums.CardType;
import dev.budget.api.card.service.CardService;
import dev.budget.api.error.FieldErrorException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CardController.class)
class CardControllerTest {

    private static final String VALID_BODY = """
            {"cardType": "DEBIT", "cardName": "My card", "last4": "1234"}""";

    private static final String VALID_UPDATE = """
            {"cardName": "New name", "last4": "5678", "active": false}""";

    private final UUID accountId = UUID.randomUUID();
    private final UUID cardId = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CardService cardService;

    @Test
    void createsCard() throws Exception {
        UUID id = UUID.randomUUID();
        Card card = new Card(accountId, CardType.DEBIT, "My card", "1234");
        ReflectionTestUtils.setField(card, "id", id);
        when(cardService.createCard(accountId, CardType.DEBIT, "My card", "1234")).thenReturn(card);

        postCard(accountId.toString(), VALID_BODY)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.accountId").value(accountId.toString()))
                .andExpect(jsonPath("$.cardType").value("DEBIT"))
                .andExpect(jsonPath("$.cardName").value("My card"))
                .andExpect(jsonPath("$.last4").value("1234"))
                .andExpect(jsonPath("$.active").value(true));
    }

    @ParameterizedTest
    @CsvSource({
            "cardName, My card, ' '",
            "last4,    1234,    123",
            "last4,    1234,    12345",
            "last4,    1234,    12a4"
    })
    void rejectsInvalidField(String field, String validValue, String invalidValue) throws Exception {
        postCard(accountId.toString(), VALID_BODY.replace(validValue, invalidValue))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", aMapWithSize(1)))
                .andExpect(jsonPath("$.errors." + field).exists());
        verifyNoInteractions(cardService);
    }

    @Test
    void reportsAllMissingFields() throws Exception {
        postCard(accountId.toString(), "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", aMapWithSize(3)));
        verifyNoInteractions(cardService);
    }

    @Test
    void rejectsUnknownCardType() throws Exception {
        postCard(accountId.toString(), VALID_BODY.replace("DEBIT", "PREPAID"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(cardService);
    }

    @Test
    void rejectsInvalidAccountId() throws Exception {
        postCard("abc", VALID_BODY)
                .andExpect(status().isBadRequest());
        verifyNoInteractions(cardService);
    }

    @Test
    void returnsConflictForSecondDebitCard() throws Exception {
        when(cardService.createCard(accountId, CardType.DEBIT, "My card", "1234"))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Account already has an active debit card"));

        postCard(accountId.toString(), VALID_BODY)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Account already has an active debit card"));
    }

    @Test
    void listsCards() throws Exception {
        UUID id = UUID.randomUUID();
        Card debit = new Card(accountId, CardType.DEBIT, "Debit card", "1234");
        ReflectionTestUtils.setField(debit, "id", id);
        Card credit = new Card(accountId, CardType.CREDIT, "Credit card", "5678");
        credit.update("Credit card", "5678", false);
        when(cardService.getCards(accountId)).thenReturn(List.of(debit, credit));

        mockMvc.perform(get("/accounts/{accountId}/cards", accountId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(id.toString()))
                .andExpect(jsonPath("$[0].accountId").value(accountId.toString()))
                .andExpect(jsonPath("$[0].cardType").value("DEBIT"))
                .andExpect(jsonPath("$[0].cardName").value("Debit card"))
                .andExpect(jsonPath("$[0].last4").value("1234"))
                .andExpect(jsonPath("$[0].active").value(true))
                .andExpect(jsonPath("$[1].cardType").value("CREDIT"))
                .andExpect(jsonPath("$[1].active").value(false));
    }

    @Test
    void returnsEmptyListWhenAccountHasNoCards() throws Exception {
        when(cardService.getCards(accountId)).thenReturn(List.of());

        mockMvc.perform(get("/accounts/{accountId}/cards", accountId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void returnsNotFoundForCardListOfUnknownAccount() throws Exception {
        when(cardService.getCards(accountId))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));

        mockMvc.perform(get("/accounts/{accountId}/cards", accountId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Account not found"));
    }

    @Test
    void updatesCard() throws Exception {
        Card card = new Card(accountId, CardType.CREDIT, "New name", "5678");
        card.update("New name", "5678", false);
        ReflectionTestUtils.setField(card, "id", cardId);
        when(cardService.updateCard(cardId, "New name", "5678", false)).thenReturn(card);

        putCard(VALID_UPDATE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(cardId.toString()))
                .andExpect(jsonPath("$.accountId").value(accountId.toString()))
                .andExpect(jsonPath("$.cardType").value("CREDIT"))
                .andExpect(jsonPath("$.cardName").value("New name"))
                .andExpect(jsonPath("$.last4").value("5678"))
                .andExpect(jsonPath("$.active").value(false));
    }

    @ParameterizedTest
    @CsvSource({
            "cardName, New name, ' '",
            "last4,    5678,     567",
            "last4,    5678,     56a8",
            "active,   false,    null"
    })
    void rejectsInvalidFieldInUpdate(String field, String validValue, String invalidValue) throws Exception {
        putCard(VALID_UPDATE.replace(validValue, invalidValue))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", aMapWithSize(1)))
                .andExpect(jsonPath("$.errors." + field).exists());
        verifyNoInteractions(cardService);
    }

    @Test
    void rejectsTooLongNameInUpdate() throws Exception {
        putCard(VALID_UPDATE.replace("New name", "a".repeat(51)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.cardName").exists());
        verifyNoInteractions(cardService);
    }

    @Test
    void reportsAllMissingFieldsInUpdate() throws Exception {
        putCard("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", aMapWithSize(3)));
        verifyNoInteractions(cardService);
    }

    @Test
    void namesFieldWhenUpdatedCardAlreadyExists() throws Exception {
        when(cardService.updateCard(cardId, "New name", "5678", false))
                .thenThrow(new FieldErrorException(HttpStatus.CONFLICT, "last4", "Card already exists"));

        putCard(VALID_UPDATE)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.last4").value("Card already exists"));
    }

    @Test
    void returnsNotFoundWhenUpdatingUnknownCard() throws Exception {
        when(cardService.updateCard(cardId, "New name", "5678", false))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Card not found"));

        putCard(VALID_UPDATE)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Card not found"));
    }

    private ResultActions putCard(String body) throws Exception {
        return mockMvc.perform(put("/cards/{cardId}", cardId)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions postCard(String accountId, String body) throws Exception {
        return mockMvc.perform(post("/accounts/{accountId}/cards", accountId)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}

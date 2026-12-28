package dev.budget.api.card.controller;

import dev.budget.api.card.entity.Card;
import dev.budget.api.card.enums.CardType;
import dev.budget.api.card.service.CardService;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CardController.class)
class CardControllerTest {

    private static final String VALID_BODY = """
            {"cardType": "DEBIT", "cardName": "My card", "last4": "1234"}""";

    private final UUID accountId = UUID.randomUUID();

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
                .andExpect(jsonPath("$.last4").value("1234"));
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
        when(cardService.getCards(accountId)).thenReturn(List.of(debit, credit));

        mockMvc.perform(get("/accounts/{accountId}/cards", accountId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(id.toString()))
                .andExpect(jsonPath("$[0].accountId").value(accountId.toString()))
                .andExpect(jsonPath("$[0].cardType").value("DEBIT"))
                .andExpect(jsonPath("$[0].cardName").value("Debit card"))
                .andExpect(jsonPath("$[0].last4").value("1234"))
                .andExpect(jsonPath("$[1].cardType").value("CREDIT"));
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

    private ResultActions postCard(String accountId, String body) throws Exception {
        return mockMvc.perform(post("/accounts/{accountId}/cards", accountId)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}

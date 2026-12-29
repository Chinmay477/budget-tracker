package dev.budget.api.balance.controller;

import dev.budget.api.balance.dto.AccountBalance;
import dev.budget.api.balance.dto.BalancesResponse;
import dev.budget.api.balance.dto.CardBalance;
import dev.budget.api.balance.dto.CardDueRequest;
import dev.budget.api.balance.dto.LastSpend;
import dev.budget.api.balance.dto.SaveBalanceRequest;
import dev.budget.api.balance.service.BalanceService;
import dev.budget.api.card.enums.CardType;
import dev.budget.api.error.FieldErrorException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BalanceController.class)
class BalanceControllerTest {

    private static final Instant TYPED_AT = Instant.parse("2026-12-20T18:29:00Z");
    private static final Instant SPENT_AT = Instant.parse("2026-12-23T14:10:00Z");

    private final UUID userId = UUID.randomUUID();
    private final UUID accountId = UUID.randomUUID();
    private final UUID cardId = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BalanceService balanceService;

    @Test
    void savesBalance() throws Exception {
        when(balanceService.saveBalance(accountId, new SaveBalanceRequest(new BigDecimal("18230.50"),
                List.of(new CardDueRequest(cardId, new BigDecimal("4500.00")))))).thenReturn(accountBalance());

        postBalance(body("18230.50", "4500.00"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountId").value(accountId.toString()))
                .andExpect(jsonPath("$.bankBalance").value(18230.50));
    }

    @Test
    void allowsNegativeDue() throws Exception {
        postBalance(body("0", "-20.50")).andExpect(status().isCreated());

        verify(balanceService).saveBalance(accountId, new SaveBalanceRequest(BigDecimal.ZERO,
                List.of(new CardDueRequest(cardId, new BigDecimal("-20.50")))));
    }

    @Test
    void allowsRequestWithoutCards() throws Exception {
        postBalance("{\"bankBalance\": 100}").andExpect(status().isCreated());

        verify(balanceService).saveBalance(accountId, new SaveBalanceRequest(new BigDecimal("100"), List.of()));
    }

    @ParameterizedTest
    @CsvSource({
            "-1,          10,          bankBalance",
            "1.234,       10,          bankBalance",
            "12345678901, 10,          bankBalance",
            "10,          1.234,       cards[0].due",
            "10,          12345678901, cards[0].due",
            "10,          null,        cards[0].due"
    })
    void rejectsInvalidAmount(String bankBalance, String due, String field) throws Exception {
        postBalance(body(bankBalance, due))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", aMapWithSize(1)))
                .andExpect(jsonPath("$.errors['" + field + "']").exists());
        verifyNoInteractions(balanceService);
    }

    @Test
    void rejectsDueWithoutCard() throws Exception {
        postBalance("{\"cards\": [{\"due\": 10}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['cards[0].cardId']").exists());
        verifyNoInteractions(balanceService);
    }

    @Test
    void namesTheWrongCard() throws Exception {
        when(balanceService.saveBalance(any(), any())).thenThrow(
                new FieldErrorException(HttpStatus.BAD_REQUEST, "cards[0].cardId", "Must be a credit card"));

        postBalance(body("10", "10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['cards[0].cardId']").value("Must be a credit card"));
    }

    @Test
    void getsBalances() throws Exception {
        when(balanceService.getBalances(userId)).thenReturn(new BalancesResponse(new BigDecimal("18230.50"),
                new BigDecimal("4500.00"), new BigDecimal("13730.50"), List.of(accountBalance())));

        mockMvc.perform(get("/users/{userId}/balances", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bankBalance").value(18230.50))
                .andExpect(jsonPath("$.cardDue").value(4500.00))
                .andExpect(jsonPath("$.leftAfterCards").value(13730.50))
                .andExpect(jsonPath("$.accounts", hasSize(1)))
                .andExpect(jsonPath("$.accounts[0].accountId").value(accountId.toString()))
                .andExpect(jsonPath("$.accounts[0].balanceEnteredAt").value("2026-12-20T18:29:00Z"))
                .andExpect(jsonPath("$.accounts[0].cardDue").value(4500.00))
                .andExpect(jsonPath("$.accounts[0].leftAfterCards").value(13730.50))
                .andExpect(jsonPath("$.accounts[0].cards[0].cardId").value(cardId.toString()))
                .andExpect(jsonPath("$.accounts[0].cards[0].cardType").value("CREDIT"))
                .andExpect(jsonPath("$.accounts[0].cards[0].due").value(4500.00))
                .andExpect(jsonPath("$.accounts[0].cards[0].spentThisMonth").value(185.00))
                .andExpect(jsonPath("$.accounts[0].cards[0].lastSpend.counterparty").value("Swiggy"))
                .andExpect(jsonPath("$.accounts[0].cards[0].lastSpend.amount").value(185.00))
                .andExpect(jsonPath("$.accounts[0].cards[0].lastSpend.txnTime").value("2026-12-23T14:10:00Z"));
    }

    @Test
    void sendsNullWhenBalanceIsUnknown() throws Exception {
        when(balanceService.getBalances(userId))
                .thenReturn(new BalancesResponse(null, BigDecimal.ZERO, null, List.of()));

        mockMvc.perform(get("/users/{userId}/balances", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", aMapWithSize(4)))
                .andExpect(jsonPath("$.bankBalance").value(nullValue()))
                .andExpect(jsonPath("$.leftAfterCards").value(nullValue()))
                .andExpect(jsonPath("$.cardDue").value(0));
    }

    @Test
    void returnsNotFoundForUnknownUser() throws Exception {
        when(balanceService.getBalances(userId))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        mockMvc.perform(get("/users/{userId}/balances", userId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("User not found"));
    }

    private ResultActions postBalance(String body) throws Exception {
        return mockMvc.perform(post("/accounts/{accountId}/balances", accountId)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String body(String bankBalance, String due) {
        return """
                {"bankBalance": %s, "cards": [{"cardId": "%s", "due": %s}]}""".formatted(bankBalance, cardId, due);
    }

    private AccountBalance accountBalance() {
        return new AccountBalance(accountId, new BigDecimal("18230.50"), TYPED_AT, new BigDecimal("4500.00"),
                new BigDecimal("13730.50"), List.of(new CardBalance(cardId, CardType.CREDIT,
                new BigDecimal("4500.00"), new BigDecimal("185.00"),
                new LastSpend("Swiggy", new BigDecimal("185.00"), SPENT_AT))));
    }
}

package dev.budget.api.transaction.controller;

import dev.budget.api.card.dto.CardInfo;
import dev.budget.api.card.enums.CardType;
import dev.budget.api.error.FieldErrorException;
import dev.budget.api.transaction.dto.ChangeKindRequest;
import dev.budget.api.transaction.dto.CreateTransactionRequest;
import dev.budget.api.transaction.dto.TransactionListResponse;
import dev.budget.api.transaction.dto.TransactionResponse;
import dev.budget.api.transaction.enums.EnteredBy;
import dev.budget.api.transaction.enums.TransactionSource;
import dev.budget.api.transaction.enums.TransactionType;
import dev.budget.api.transaction.service.TransactionService;
import dev.budget.parser.dto.enums.EntryType;
import dev.budget.parser.dto.enums.PaymentMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransactionController.class)
class TransactionControllerTest {

    private static final Instant TXN_TIME = Instant.parse("2026-12-24T04:30:00Z");

    private static final String VALID_BODY = """
            {"kind": "INCOME", "amount": 65000.00, "txnTime": "2026-12-24T04:30:00Z", "counterparty": "Salary",
             "cardId": null, "paymentMode": "NEFT", "note": "December"}""";

    private final UUID userId = UUID.randomUUID();
    private final UUID accountId = UUID.randomUUID();
    private final UUID cardId = UUID.randomUUID();
    private final UUID transactionId = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TransactionService transactionService;

    // POST /accounts/{accountId}/transactions

    @Test
    void createsTransaction() throws Exception {
        when(transactionService.createTransaction(accountId, new CreateTransactionRequest(TransactionType.INCOME,
                new BigDecimal("65000.00"), TXN_TIME, "Salary", null, PaymentMode.NEFT, "December")))
                .thenReturn(salary());

        postTransaction(accountId.toString(), VALID_BODY)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(transactionId.toString()))
                .andExpect(jsonPath("$.accountId").value(accountId.toString()))
                .andExpect(jsonPath("$.card").value(nullValue()))
                .andExpect(jsonPath("$.onCreditCard").value(false))
                .andExpect(jsonPath("$.amount").value(65000.00))
                .andExpect(jsonPath("$.entryType").value("CREDIT"))
                .andExpect(jsonPath("$.kind").value("INCOME"))
                .andExpect(jsonPath("$.txnTime").value("2026-12-24T04:30:00Z"))
                .andExpect(jsonPath("$.counterparty").value("Salary"))
                .andExpect(jsonPath("$.paymentMode").value("NEFT"))
                .andExpect(jsonPath("$.note").value("December"))
                .andExpect(jsonPath("$.enteredBy").value("MANUAL"));
    }

    @ParameterizedTest
    @CsvSource({
            "amount,       65000.00, 0",
            "amount,       65000.00, -1",
            "amount,       65000.00, 1.234",
            "amount,       65000.00, 12345678901",
            "counterparty, Salary,   ' '"
    })
    void rejectsInvalidField(String field, String validValue, String invalidValue) throws Exception {
        assertInvalid(field, VALID_BODY.replace(validValue, invalidValue));
    }

    @Test
    void rejectsTooLongText() throws Exception {
        assertInvalid("counterparty", VALID_BODY.replace("Salary", "a".repeat(256)));
        assertInvalid("note", VALID_BODY.replace("December", "a".repeat(501)));
    }

    @Test
    void reportsAllMissingFields() throws Exception {
        postTransaction(accountId.toString(), "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", aMapWithSize(5)))
                .andExpect(jsonPath("$.errors.kind").exists())
                .andExpect(jsonPath("$.errors.amount").exists())
                .andExpect(jsonPath("$.errors.txnTime").exists())
                .andExpect(jsonPath("$.errors.counterparty").exists())
                .andExpect(jsonPath("$.errors.paymentMode").exists());
        verifyNoInteractions(transactionService);
    }

    @ParameterizedTest
    @CsvSource({"INCOME, GIFT", "NEFT, CASH", "2026-12-24T04:30:00Z, tomorrow"})
    void rejectsUnreadableValue(String validValue, String invalidValue) throws Exception {
        postTransaction(accountId.toString(), VALID_BODY.replace(validValue, invalidValue))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(transactionService);
    }

    @Test
    void returnsNotFoundForUnknownAccount() throws Exception {
        when(transactionService.createTransaction(any(), any()))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));

        postTransaction(accountId.toString(), VALID_BODY)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Account not found"));
    }

    // GET /users/{userId}/transactions

    @Test
    void listsTransactions() throws Exception {
        when(transactionService.getTransactions(userId, TransactionSource.ALL, null, null, 0, 50))
                .thenReturn(new TransactionListResponse(List.of(swiggy(), salary()), true));

        mockMvc.perform(get("/users/{userId}/transactions", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.items[0].card.id").value(cardId.toString()))
                .andExpect(jsonPath("$.items[0].card.cardType").value("CREDIT"))
                .andExpect(jsonPath("$.items[0].card.cardName").value("My card"))
                .andExpect(jsonPath("$.items[0].card.last4").value("5678"))
                .andExpect(jsonPath("$.items[0].onCreditCard").value(true))
                .andExpect(jsonPath("$.items[1].card").value(nullValue()));
    }

    @Test
    void passesFiltersToService() throws Exception {
        mockMvc.perform(get("/users/{userId}/transactions", userId)
                        .param("source", "CREDIT_CARD")
                        .param("accountId", accountId.toString())
                        .param("cardId", cardId.toString())
                        .param("page", "2")
                        .param("size", "4"))
                .andExpect(status().isOk());

        verify(transactionService).getTransactions(userId, TransactionSource.CREDIT_CARD, accountId, cardId, 2, 4);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 100})
    void allowsSmallestAndLargestSize(int size) throws Exception {
        mockMvc.perform(get("/users/{userId}/transactions", userId).param("size", String.valueOf(size)))
                .andExpect(status().isOk());

        verify(transactionService).getTransactions(userId, TransactionSource.ALL, null, null, 0, size);
    }

    @ParameterizedTest
    @CsvSource({"page, -1", "size, 0", "size, 101", "source, OTHER", "accountId, abc", "cardId, abc"})
    void rejectsInvalidFilter(String name, String value) throws Exception {
        mockMvc.perform(get("/users/{userId}/transactions", userId).param(name, value))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(transactionService);
    }

    @Test
    void returnsNotFoundForUnknownUser() throws Exception {
        when(transactionService.getTransactions(userId, TransactionSource.ALL, null, null, 0, 50))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        mockMvc.perform(get("/users/{userId}/transactions", userId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("User not found"));
    }

    // PATCH /transactions/{transactionId}

    @Test
    void changesKind() throws Exception {
        when(transactionService.changeKind(transactionId, new ChangeKindRequest(TransactionType.CARD_PAYMENT, cardId)))
                .thenReturn(swiggy());

        patchTransaction("{\"kind\": \"CARD_PAYMENT\", \"cardId\": \"" + cardId + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(transactionId.toString()));
    }

    @Test
    void rejectsMissingKind() throws Exception {
        patchTransaction("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", aMapWithSize(1)))
                .andExpect(jsonPath("$.errors.kind").exists());
        verifyNoInteractions(transactionService);
    }

    @Test
    void namesFieldWhenChangeIsNotAllowed() throws Exception {
        when(transactionService.changeKind(transactionId, new ChangeKindRequest(TransactionType.INCOME, null)))
                .thenThrow(new FieldErrorException(HttpStatus.BAD_REQUEST, "kind", "Not allowed for this transaction"));

        patchTransaction("{\"kind\": \"INCOME\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.kind").value("Not allowed for this transaction"));
    }

    private void assertInvalid(String field, String body) throws Exception {
        postTransaction(accountId.toString(), body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", aMapWithSize(1)))
                .andExpect(jsonPath("$.errors." + field).exists());
        verifyNoInteractions(transactionService);
    }

    private ResultActions postTransaction(String accountId, String body) throws Exception {
        return mockMvc.perform(post("/accounts/{accountId}/transactions", accountId)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions patchTransaction(String body) throws Exception {
        return mockMvc.perform(patch("/transactions/{transactionId}", transactionId)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private TransactionResponse salary() {
        return new TransactionResponse(transactionId, accountId, null, false, new BigDecimal("65000.00"),
                EntryType.CREDIT, TransactionType.INCOME, TXN_TIME, "Salary", PaymentMode.NEFT, "December",
                EnteredBy.MANUAL);
    }

    private TransactionResponse swiggy() {
        return new TransactionResponse(transactionId, accountId,
                new CardInfo(cardId, CardType.CREDIT, "My card", "5678"), true, new BigDecimal("185.00"),
                EntryType.DEBIT, TransactionType.EXPENSE, TXN_TIME, "Swiggy", PaymentMode.CARD, null,
                EnteredBy.EMAIL);
    }
}

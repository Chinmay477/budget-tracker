package dev.budget.api.account.controller;

import dev.budget.api.account.entity.Account;
import dev.budget.api.account.service.AccountService;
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

@WebMvcTest(AccountController.class)
class AccountControllerTest {

    private static final String VALID_BODY = """
            {"bankCode": "HDFC", "name": "Salary", "last4": "1234"}""";

    private final UUID userId = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccountService accountService;

    @Test
    void createsAccount() throws Exception {
        UUID id = UUID.randomUUID();
        Account account = new Account(userId, "HDFC", "Salary", "1234");
        ReflectionTestUtils.setField(account, "id", id);
        when(accountService.createAccount(userId, "HDFC", "Salary", "1234")).thenReturn(account);

        postAccount(userId.toString(), VALID_BODY)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.bankCode").value("HDFC"))
                .andExpect(jsonPath("$.name").value("Salary"))
                .andExpect(jsonPath("$.last4").value("1234"));
    }

    @ParameterizedTest
    @CsvSource({
            "bankCode, HDFC,   ' '",
            "name,     Salary, ' '",
            "last4,    1234,   123",
            "last4,    1234,   12345",
            "last4,    1234,   12a4"
    })
    void rejectsInvalidField(String field, String validValue, String invalidValue) throws Exception {
        postAccount(userId.toString(), VALID_BODY.replace(validValue, invalidValue))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", aMapWithSize(1)))
                .andExpect(jsonPath("$.errors." + field).exists());
        verifyNoInteractions(accountService);
    }

    @Test
    void reportsAllMissingFields() throws Exception {
        postAccount(userId.toString(), "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", aMapWithSize(3)));
        verifyNoInteractions(accountService);
    }

    @Test
    void rejectsInvalidUserId() throws Exception {
        postAccount("abc", VALID_BODY)
                .andExpect(status().isBadRequest());
        verifyNoInteractions(accountService);
    }

    @Test
    void returnsNotFoundForUnknownUser() throws Exception {
        when(accountService.createAccount(userId, "HDFC", "Salary", "1234"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        postAccount(userId.toString(), VALID_BODY)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("User not found"));
    }

    @Test
    void listsAccounts() throws Exception {
        UUID id = UUID.randomUUID();
        Account salary = new Account(userId, "HDFC", "Salary", "1234");
        ReflectionTestUtils.setField(salary, "id", id);
        Account savings = new Account(userId, "HDFC", "Savings", "5678");
        when(accountService.getAccounts(userId)).thenReturn(List.of(salary, savings));

        mockMvc.perform(get("/users/{userId}/accounts", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(id.toString()))
                .andExpect(jsonPath("$[0].bankCode").value("HDFC"))
                .andExpect(jsonPath("$[0].name").value("Salary"))
                .andExpect(jsonPath("$[0].last4").value("1234"))
                .andExpect(jsonPath("$[1].name").value("Savings"));
    }

    @Test
    void returnsEmptyListWhenUserHasNoAccounts() throws Exception {
        when(accountService.getAccounts(userId)).thenReturn(List.of());

        mockMvc.perform(get("/users/{userId}/accounts", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void returnsNotFoundForAccountListOfUnknownUser() throws Exception {
        when(accountService.getAccounts(userId))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        mockMvc.perform(get("/users/{userId}/accounts", userId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("User not found"));
    }

    @Test
    void updatesAccount() throws Exception {
        UUID id = UUID.randomUUID();
        Account account = new Account(userId, "HDFC", "Salary", "1234");
        ReflectionTestUtils.setField(account, "id", id);
        when(accountService.updateAccount(id, "HDFC", "Salary", "1234")).thenReturn(account);

        putAccount(id, VALID_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.bankCode").value("HDFC"))
                .andExpect(jsonPath("$.name").value("Salary"))
                .andExpect(jsonPath("$.last4").value("1234"));
    }

    @Test
    void rejectsInvalidUpdate() throws Exception {
        putAccount(UUID.randomUUID(), "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", aMapWithSize(3)));
        verifyNoInteractions(accountService);
    }

    private ResultActions putAccount(UUID accountId, String body) throws Exception {
        return mockMvc.perform(put("/accounts/{accountId}", accountId)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions postAccount(String userId, String body) throws Exception {
        return mockMvc.perform(post("/users/{userId}/accounts", userId)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}

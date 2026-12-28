package dev.budget.api.bank.controller;

import dev.budget.api.bank.entity.Bank;
import dev.budget.api.bank.service.BankService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BankController.class)
class BankControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BankService bankService;

    @Test
    void listsSupportedBanks() throws Exception {
        // Mocked because banks are only created by the database migration, so Bank has no public constructor
        Bank bank = mock(Bank.class);
        when(bank.getCode()).thenReturn("HDFC");
        when(bank.getName()).thenReturn("HDFC Bank");
        when(bankService.getSupportedBanks()).thenReturn(List.of(bank));

        mockMvc.perform(get("/banks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0]", aMapWithSize(2)))
                .andExpect(jsonPath("$[0].code").value("HDFC"))
                .andExpect(jsonPath("$[0].name").value("HDFC Bank"));
    }
}

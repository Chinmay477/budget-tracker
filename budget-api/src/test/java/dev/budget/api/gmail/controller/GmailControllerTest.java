package dev.budget.api.gmail.controller;

import dev.budget.api.gmail.dto.SyncResponse;
import dev.budget.api.gmail.service.GmailSyncService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GmailController.class)
class GmailControllerTest {

    private final UUID userId = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GmailSyncService gmailSyncService;

    @Test
    void returnsResultOfSync() throws Exception {
        when(gmailSyncService.sync(userId)).thenReturn(new SyncResponse(5, 4, 1));

        mockMvc.perform(post("/users/{userId}/gmail/sync", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.found").value(5))
                .andExpect(jsonPath("$.saved").value(4))
                .andExpect(jsonPath("$.failed").value(1));
    }

    @Test
    void returnsNotFoundForUnknownUser() throws Exception {
        when(gmailSyncService.sync(userId))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        mockMvc.perform(post("/users/{userId}/gmail/sync", userId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("User not found"));
    }

    @Test
    void hidesDetailsWhenGmailFails() throws Exception {
        when(gmailSyncService.sync(userId)).thenThrow(new IllegalStateException("invalid_grant"));

        mockMvc.perform(post("/users/{userId}/gmail/sync", userId))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("Something went wrong. Try again."));
    }
}

package dev.budget.api.gmail.controller;

import dev.budget.api.gmail.dto.SyncResponse;
import dev.budget.api.gmail.service.GmailSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class GmailController {

    private final GmailSyncService gmailSyncService;

    @PostMapping("/users/{userId}/gmail/sync")
    public SyncResponse sync(@PathVariable UUID userId) {
        return gmailSyncService.sync(userId);
    }
}

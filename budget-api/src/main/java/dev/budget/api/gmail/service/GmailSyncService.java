package dev.budget.api.gmail.service;

import dev.budget.api.gmail.client.GmailClient;
import dev.budget.api.gmail.client.GmailProperties;
import dev.budget.api.gmail.dto.SyncResponse;
import dev.budget.api.gmail.entity.IngestState;
import dev.budget.api.gmail.repository.IngestStateRepository;
import dev.budget.api.transaction.dto.BankEmail;
import dev.budget.api.transaction.service.TransactionService;
import dev.budget.api.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class GmailSyncService {

    private final GmailClient gmailClient;
    private final GmailProperties properties;
    private final IngestStateRepository ingestStateRepository;
    private final TransactionService transactionService;
    private final UserService userService;
    private final Clock clock;

    public SyncResponse sync(UUID userId) {
        userService.getUser(userId); // 404 if the user does not exist

        Instant now = clock.instant();
        Instant startTime = properties.startDate().atStartOfDay(clock.getZone()).toInstant();
        String accessToken = gmailClient.getAccessToken();
        List<String> ids = gmailClient.findMessageIds(accessToken,
                properties.search() + " after:" + searchFrom(userId, startTime).getEpochSecond());

        int saved = 0;
        int failed = 0;
        for (String id : ids.reversed()) { // Gmail lists the newest first
            try {
                if (saveEmail(userId, id, accessToken, startTime)) {
                    saved++;
                }
            } catch (RuntimeException ex) {
                failed++;
                log.error("Email could not be processed: {}", id, ex);
            }
        }

        // After a failure, keep the old time so the next sync covers the same period again
        if (failed == 0) {
            ingestStateRepository.save(new IngestState(userId, now));
        }
        log.info("Gmail sync: {} found, {} saved, {} failed", ids.size(), saved, failed);
        return new SyncResponse(ids.size(), saved, failed);
    }

    private boolean saveEmail(UUID userId, String messageId, String accessToken, Instant startTime) {
        if (transactionService.isProcessed(userId, messageId)) {
            return false;
        }
        BankEmail email = gmailClient.fetchEmail(accessToken, messageId);
        if (!properties.sender().equalsIgnoreCase(email.sender())) {
            log.warn("Email skipped: not from the bank's address");
            return false;
        }
        return transactionService.saveEmail(userId, email, startTime);
    }

    private Instant searchFrom(UUID userId, Instant startTime) {
        return ingestStateRepository.findById(userId)
                .map(state -> state.getLastSyncedAt().minus(properties.overlap()))
                .filter(from -> from.isAfter(startTime))
                .orElse(startTime);
    }
}

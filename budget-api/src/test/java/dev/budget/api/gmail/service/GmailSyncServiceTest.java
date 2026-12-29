package dev.budget.api.gmail.service;

import dev.budget.api.gmail.client.GmailClient;
import dev.budget.api.gmail.client.GmailProperties;
import dev.budget.api.gmail.dto.SyncResponse;
import dev.budget.api.gmail.entity.IngestState;
import dev.budget.api.gmail.repository.IngestStateRepository;
import dev.budget.api.transaction.dto.BankEmail;
import dev.budget.api.transaction.service.TransactionService;
import dev.budget.api.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GmailSyncServiceTest {

    private static final String TOKEN = "access-token";
    private static final String SENDER = "alerts@bank.test";
    private static final Instant NOW = Instant.parse("2027-01-10T04:30:00Z");
    private static final Instant START_TIME = Instant.parse("2026-12-29T18:30:00Z"); // 30 Dec, 00:00 in India

    private final UUID userId = UUID.randomUUID();

    @Mock
    private GmailClient gmailClient;

    @Mock
    private IngestStateRepository ingestStateRepository;

    @Mock
    private TransactionService transactionService;

    @Mock
    private UserService userService;

    private GmailSyncService gmailSyncService;

    @BeforeEach
    void setUp() {
        GmailProperties properties = new GmailProperties("id", "secret", "refresh", LocalDate.of(2026, 12, 30),
                SENDER, "label:test -OTP", Duration.ofDays(2), "token-url", "messages-url");
        gmailSyncService = new GmailSyncService(gmailClient, properties, ingestStateRepository, transactionService,
                userService, Clock.fixed(NOW, ZoneId.of("Asia/Kolkata")));
        // Lenient because an unknown user fails before Gmail is called
        lenient().when(gmailClient.getAccessToken()).thenReturn(TOKEN);
    }

    @Test
    void firstSyncSearchesFromStartDate() {
        gmailSyncService.sync(userId);

        verify(gmailClient).findMessageIds(TOKEN, "label:test -OTP after:1798569000");
    }

    @ParameterizedTest
    @CsvSource({
            // Two days before the last sync
            "2027-01-09T04:30:00Z, 2027-01-07T04:30:00Z",
            // Two days before would be earlier than the start date
            "2026-12-30T04:30:00Z, 2026-12-29T18:30:00Z"
    })
    void laterSyncGoesBackTwoDays(Instant lastSync, Instant expected) {
        when(ingestStateRepository.findById(userId)).thenReturn(Optional.of(new IngestState(userId, lastSync)));

        gmailSyncService.sync(userId);

        verify(gmailClient).findMessageIds(TOKEN, "label:test -OTP after:" + expected.getEpochSecond());
    }

    @Test
    void savesOldestEmailFirst() {
        givenFound("newest", "oldest");
        BankEmail newest = givenEmail("newest", SENDER);
        BankEmail oldest = givenEmail("oldest", SENDER);
        when(transactionService.saveEmail(any(), any(), any())).thenReturn(true);

        assertThat(gmailSyncService.sync(userId)).isEqualTo(new SyncResponse(2, 2, 0));

        InOrder order = inOrder(transactionService);
        order.verify(transactionService).saveEmail(userId, oldest, START_TIME);
        order.verify(transactionService).saveEmail(userId, newest, START_TIME);
    }

    @Test
    void doesNotCountEmailThatWasNotSaved() {
        givenFound("m1");
        givenEmail("m1", SENDER);
        when(transactionService.saveEmail(any(), any(), any())).thenReturn(false);

        assertThat(gmailSyncService.sync(userId)).isEqualTo(new SyncResponse(1, 0, 0));
    }

    @Test
    void doesNotFetchProcessedEmailAgain() {
        givenFound("m1");
        when(transactionService.isProcessed(userId, "m1")).thenReturn(true);

        assertThat(gmailSyncService.sync(userId)).isEqualTo(new SyncResponse(1, 0, 0));

        verify(gmailClient, never()).fetchEmail(anyString(), anyString());
        verify(transactionService, never()).saveEmail(any(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"other@bank.test", "alerts@bank.test.evil.com", "my-alerts@bank.test", ""})
    void skipsEmailFromAnotherSender(String sender) {
        givenFound("m1");
        givenEmail("m1", sender);

        assertThat(gmailSyncService.sync(userId)).isEqualTo(new SyncResponse(1, 0, 0));

        verify(transactionService, never()).saveEmail(any(), any(), any());
    }

    @Test
    void remembersWhenSyncStarted() {
        gmailSyncService.sync(userId);

        ArgumentCaptor<IngestState> captor = ArgumentCaptor.forClass(IngestState.class);
        verify(ingestStateRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo(userId);
        assertThat(captor.getValue().getLastSyncedAt()).isEqualTo(NOW);
    }

    @Test
    void continuesAfterFailedEmailButKeepsOldSyncTime() {
        givenFound("m3", "m2", "m1");
        givenEmail("m1", SENDER);
        BankEmail third = givenEmail("m3", SENDER);
        when(gmailClient.fetchEmail(TOKEN, "m2")).thenThrow(new IllegalStateException("Gmail failed"));
        when(transactionService.saveEmail(any(), any(), any())).thenReturn(true);

        assertThat(gmailSyncService.sync(userId)).isEqualTo(new SyncResponse(3, 2, 1));

        verify(transactionService).saveEmail(userId, third, START_TIME);
        verify(ingestStateRepository, never()).save(any());
    }

    @Test
    void keepsOldSyncTimeWhenSearchFails() {
        IllegalStateException failure = new IllegalStateException("Gmail failed");
        when(gmailClient.findMessageIds(eq(TOKEN), anyString())).thenThrow(failure);

        assertThatThrownBy(() -> gmailSyncService.sync(userId)).isSameAs(failure);
        verify(ingestStateRepository, never()).save(any());
    }

    @Test
    void doesNotCallGmailForUnknownUser() {
        ResponseStatusException notFound = new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        when(userService.getUser(userId)).thenThrow(notFound);

        assertThatThrownBy(() -> gmailSyncService.sync(userId)).isSameAs(notFound);
        verifyNoInteractions(gmailClient);
    }

    private void givenFound(String... ids) {
        when(gmailClient.findMessageIds(eq(TOKEN), anyString())).thenReturn(List.of(ids));
    }

    private BankEmail givenEmail(String id, String sender) {
        BankEmail email = new BankEmail(id, sender, "Alert", NOW, "<p>bank email</p>");
        when(gmailClient.fetchEmail(TOKEN, id)).thenReturn(email);
        return email;
    }
}

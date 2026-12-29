package dev.budget.api.gmail.client;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.time.Duration;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks that application.yml is read correctly. The secrets are test values.
 */
@SpringJUnitConfig(classes = GmailPropertiesTest.Config.class,
        initializers = ConfigDataApplicationContextInitializer.class)
@TestPropertySource(properties = {"GMAIL_CLIENT_ID=my-id", "GMAIL_CLIENT_SECRET=my-secret",
        "GMAIL_REFRESH_TOKEN=my-token"})
class GmailPropertiesTest {

    @Autowired
    private GmailProperties properties;

    @Test
    void readsSettings() {
        assertThat(properties.clientId()).isEqualTo("my-id");
        assertThat(properties.clientSecret()).isEqualTo("my-secret");
        assertThat(properties.refreshToken()).isEqualTo("my-token");
        assertThat(properties.startDate()).isEqualTo(LocalDate.of(2026, 12, 30));
        assertThat(properties.sender()).isEqualTo("alerts@hdfcbank.bank.in");
        assertThat(properties.search()).isEqualTo("label:hdfc-alerts -OTP -\"one time password\"");
        assertThat(properties.overlap()).isEqualTo(Duration.ofDays(2));
        assertThat(properties.tokenUrl()).isEqualTo("https://oauth2.googleapis.com/token");
        assertThat(properties.messagesUrl()).isEqualTo("https://gmail.googleapis.com/gmail/v1/users/me/messages");
    }

    @EnableConfigurationProperties(GmailProperties.class)
    static class Config {
    }
}

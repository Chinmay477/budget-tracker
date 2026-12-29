package dev.budget.api.gmail.client;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.Duration;
import java.time.LocalDate;

@ConfigurationProperties("gmail")
public record GmailProperties(String clientId, String clientSecret, String refreshToken,
                              @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                              String sender, String search, Duration overlap,
                              String tokenUrl, String messagesUrl) {
}
package dev.budget.api.gmail.client;

import dev.budget.api.gmail.dto.GmailMessage;
import dev.budget.api.gmail.dto.GmailMessageList;
import dev.budget.api.gmail.dto.GmailToken;
import dev.budget.api.transaction.dto.BankEmail;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

@Component
@EnableConfigurationProperties(GmailProperties.class)
@RequiredArgsConstructor
public class GmailClient {

    private final GmailProperties properties;
    private final RestClient restClient = RestClient.create();

    /**
     * Get an access token from Gmail using the refresh token.
     */
    public String getAccessToken() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());
        form.add("refresh_token", properties.refreshToken());
        form.add("grant_type", "refresh_token");

        return restClient.post().uri(properties.tokenUrl())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(GmailToken.class)
                .accessToken();
    }

    /**
     * Find all message IDs matching the given query.
     */
    public List<String> findMessageIds(String accessToken, String query) {
        List<String> ids = new ArrayList<>();
        String nextPage = null;
        do {
            Optional<String> pageToken = Optional.ofNullable(nextPage);
            GmailMessageList page = restClient.get()
                    .uri(properties.messagesUrl(), uri -> uri.queryParam("q", "{q}")
                            .queryParamIfPresent("pageToken", pageToken)
                            .build(query))
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .retrieve()
                    .body(GmailMessageList.class);

            // Gmail leaves out "messages" when nothing matches
            if (page.messages() != null) {
                page.messages().forEach(item -> ids.add(item.id()));
            }
            nextPage = page.nextPageToken();
        } while (nextPage != null);
        return ids;
    }

    /**
     * Fetch a single email by its message ID.
     */
    public BankEmail fetchEmail(String accessToken, String messageId) {
        GmailMessage message = restClient.get()
                .uri(properties.messagesUrl() + "/{id}?format=full", messageId)
                .headers(headers -> headers.setBearerAuth(accessToken))
                .retrieve()
                .body(GmailMessage.class);

        return new BankEmail(message.id(),
                emailAddress(header(message, "From")),
                header(message, "Subject"),
                Instant.ofEpochMilli(Long.parseLong(message.internalDate())),
                findHtml(message.payload()).orElse(""));
    }

    /**
     * Extract a header value from a Gmail message.
     */
    private static String header(GmailMessage message, String name) {
        return message.payload().headers().stream()
                .filter(header -> header.name().equalsIgnoreCase(name))
                .map(GmailMessage.Header::value)
                .findFirst()
                .orElse("");
    }

    /**
     * Extract the email address from a "From" header.
     */
    private static String emailAddress(String from) {
        int start = from.lastIndexOf('<');
        int end = from.lastIndexOf('>');
        return start >= 0 && end > start ? from.substring(start + 1, end).trim() : from.trim();
    }

    /**
     * Recursively search for the HTML part of a Gmail message.
     */
    private static Optional<String> findHtml(GmailMessage.Part part) {
        if ("text/html".equals(part.mimeType()) && part.body() != null && part.body().data() != null) {
            byte[] html = Base64.getUrlDecoder().decode(part.body().data());
            return Optional.of(new String(html, StandardCharsets.UTF_8));
        }
        if (part.parts() == null) {
            return Optional.empty();
        }
        return part.parts().stream().map(GmailClient::findHtml).flatMap(Optional::stream).findFirst();
    }
}

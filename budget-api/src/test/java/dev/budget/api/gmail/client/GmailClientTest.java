package dev.budget.api.gmail.client;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.budget.api.transaction.dto.BankEmail;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.web.client.HttpClientErrorException;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Queue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Runs against a small local server instead of Google.
 */
class GmailClientTest {

    private static final String QUERY = "label:hdfc-alerts -OTP -\"one time password\" after:1798569000";

    private final Queue<String> answers = new ArrayDeque<>();
    private final List<Request> requests = new ArrayList<>();
    private int status = 200;

    private HttpServer server;
    private GmailClient gmailClient;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", this::answer);
        server.start();

        String url = "http://" + server.getAddress().getAddress().getHostAddress() + ":" + server.getAddress().getPort();
        gmailClient = new GmailClient(new GmailProperties("my-id", "my-secret", "1//refresh", LocalDate.EPOCH,
                "sender", "search", Duration.ofDays(2), url + "/token", url + "/messages"));
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void getsAccessToken() {
        answers.add("""
                {"access_token": "abc", "expires_in": 3599, "token_type": "Bearer"}""");

        assertThat(gmailClient.getAccessToken()).isEqualTo("abc");

        Request request = requests.getFirst();
        assertThat(request.method()).isEqualTo("POST");
        assertThat(request.path()).isEqualTo("/token");
        assertThat(decode(request.body()).split("&")).containsExactlyInAnyOrder("client_id=my-id",
                "client_secret=my-secret", "refresh_token=1//refresh", "grant_type=refresh_token");
    }

    @Test
    void failsWhenRefreshTokenExpired() {
        status = 400;
        answers.add("""
                {"error": "invalid_grant"}""");

        assertThatExceptionOfType(HttpClientErrorException.class).isThrownBy(() -> gmailClient.getAccessToken());
    }

    @Test
    void findsEmailsOnAllPages() {
        answers.add("""
                {"messages": [{"id": "m3", "threadId": "t3"}, {"id": "m2"}], "nextPageToken": "page-2"}""");
        answers.add("""
                {"messages": [{"id": "m1"}], "resultSizeEstimate": 3}""");

        assertThat(gmailClient.findMessageIds("abc", QUERY)).containsExactly("m3", "m2", "m1");

        assertThat(requests).hasSize(2).allSatisfy(request -> {
            assertThat(request.path()).isEqualTo("/messages");
            assertThat(request.authorization()).isEqualTo("Bearer abc");
        });
        assertThat(decode(requests.get(0).query())).isEqualTo("q=" + QUERY);
        assertThat(decode(requests.get(1).query())).isEqualTo("q=" + QUERY + "&pageToken=page-2");
    }

    @Test
    void findsNothingWhenNoEmailMatches() {
        answers.add("""
                {"resultSizeEstimate": 0}""");

        assertThat(gmailClient.findMessageIds("abc", QUERY)).isEmpty();
    }

    @Test
    void fetchesEmail() {
        answers.add(message("HDFC Bank <alerts@bank.test>", htmlPart("<p>₹290 paid</p>")));

        BankEmail email = gmailClient.fetchEmail("abc", "m1");

        assertThat(email.messageId()).isEqualTo("m1");
        assertThat(email.sender()).isEqualTo("alerts@bank.test");
        assertThat(email.subject()).isEqualTo("Alert");
        assertThat(email.receivedAt()).isEqualTo("2026-12-30T04:30:00Z");
        assertThat(email.html()).isEqualTo("<p>₹290 paid</p>");
        assertThat(requests.getFirst().path()).isEqualTo("/messages/m1");
        assertThat(requests.getFirst().query()).isEqualTo("format=full");
        assertThat(requests.getFirst().authorization()).isEqualTo("Bearer abc");
    }

    @Test
    void findsHtmlInsideNestedParts() {
        String text = "{\"mimeType\": \"text/plain\", \"body\": {\"data\": \"%s\"}}".formatted(encode("plain text"));
        String inner = "{\"mimeType\": \"multipart/alternative\", \"body\": {\"size\": 0}, \"parts\": [%s, {%s}]}"
                .formatted(text, htmlPart("<p>paid</p>"));
        answers.add(message("alerts@bank.test",
                "\"mimeType\": \"multipart/mixed\", \"body\": {\"size\": 0}, \"parts\": [%s]".formatted(inner)));

        assertThat(gmailClient.fetchEmail("abc", "m1").html()).isEqualTo("<p>paid</p>");
    }

    @Test
    void returnsEmptyTextWhenEmailHasNoHtml() {
        answers.add(message("alerts@bank.test",
                "\"mimeType\": \"text/plain\", \"body\": {\"data\": \"%s\"}".formatted(encode("plain text"))));

        assertThat(gmailClient.fetchEmail("abc", "m1").html()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
            "alerts@bank.test, alerts@bank.test",
            "HDFC Bank <alerts@bank.test>, alerts@bank.test",
            // Only the real address counts, not the name in front of it
            "alerts@bank.test <someone@evil.test>, someone@evil.test",
            "<alerts@bank.test> <someone@evil.test>, someone@evil.test"
    })
    void readsSenderAddress(String from, String expected) {
        answers.add(message(from, htmlPart("<p>paid</p>")));

        assertThat(gmailClient.fetchEmail("abc", "m1").sender()).isEqualTo(expected);
    }

    private void answer(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        requests.add(new Request(exchange.getRequestMethod(), exchange.getRequestURI().getPath(),
                exchange.getRequestURI().getRawQuery(), exchange.getRequestHeaders().getFirst("Authorization"), body));

        byte[] answer = answers.remove().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(status, answer.length);
        exchange.getResponseBody().write(answer);
        exchange.close();
    }

    private static String message(String from, String payload) {
        return """
                {"id": "m1", "threadId": "t1", "internalDate": "1798605000000", "payload": {
                 "headers": [{"name": "from", "value": "%s"}, {"name": "Subject", "value": "Alert"}], %s}}"""
                .formatted(from, payload);
    }

    private static String htmlPart(String html) {
        return "\"mimeType\": \"text/html\", \"body\": {\"data\": \"%s\"}".formatted(encode(html));
    }

    private static String encode(String text) {
        return Base64.getUrlEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String decode(String text) {
        return URLDecoder.decode(text, StandardCharsets.UTF_8);
    }

    private record Request(String method, String path, String query, String authorization, String body) {
    }
}

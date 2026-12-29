package dev.budget.api.gmail.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record GmailToken(@JsonProperty("access_token") String accessToken) {
}

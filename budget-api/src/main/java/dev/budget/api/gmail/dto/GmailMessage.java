package dev.budget.api.gmail.dto;

import java.util.List;

public record GmailMessage(String id, String internalDate, Part payload) {

    public record Part(String mimeType, List<Header> headers, Body body, List<Part> parts) {
    }

    public record Header(String name, String value) {
    }

    public record Body(String data) {
    }
}

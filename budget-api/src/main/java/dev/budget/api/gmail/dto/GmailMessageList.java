package dev.budget.api.gmail.dto;

import java.util.List;

public record GmailMessageList(List<Item> messages, String nextPageToken) {

    public record Item(String id) {
    }
}
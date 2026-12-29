package dev.budget.api.gmail.dto;

public record SyncResponse(int found, int saved, int failed) {
}

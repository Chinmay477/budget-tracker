package dev.budget.api.account.dto;

import dev.budget.api.account.entity.Account;

import java.util.UUID;

public record AccountResponse(UUID id, String bankCode, String name, String last4) {

    public static AccountResponse from(Account account) {
        return new AccountResponse(account.getId(), account.getBankCode(), account.getName(), account.getLast4());
    }
}

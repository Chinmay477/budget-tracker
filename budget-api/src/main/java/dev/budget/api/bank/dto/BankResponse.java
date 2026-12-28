package dev.budget.api.bank.dto;

import dev.budget.api.bank.entity.Bank;

public record BankResponse(String code, String name) {

    public static BankResponse from(Bank bank) {
        return new BankResponse(bank.getCode(), bank.getName());
    }

}

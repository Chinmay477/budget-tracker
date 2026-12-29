package dev.budget.api.balance.dto;

import dev.budget.api.transaction.entity.Transaction;

import java.math.BigDecimal;
import java.time.Instant;

public record LastSpend(String counterparty, BigDecimal amount, Instant txnTime) {

    public static LastSpend from(Transaction txn) {
        return new LastSpend(txn.getCounterParty(), txn.getAmount(), txn.getTxnTime());
    }
}

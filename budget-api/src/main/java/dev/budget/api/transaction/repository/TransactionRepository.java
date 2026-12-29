package dev.budget.api.transaction.repository;

import dev.budget.api.transaction.entity.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

    boolean existsByUserIdAndEmailMessageId(UUID userId, String emailMessageId);

    List<Transaction> findByUserIdOrderByTxnTimeDesc(UUID userId);

}

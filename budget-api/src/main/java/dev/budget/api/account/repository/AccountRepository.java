package dev.budget.api.account.repository;

import dev.budget.api.account.entity.Account;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    boolean existsByUserIdAndBankCodeAndLast4(UUID userId, String bankCode, String last4);

    List<Account> findByUserIdOrderByCreatedAt(UUID userId);

    boolean existsByUserIdAndBankCodeAndLast4AndIdNot(UUID userId, String bankCode, String last4, UUID id);

    Optional<Account> findByUserIdAndBankCodeAndLast4(UUID userId, String bankCode, String last4);

}

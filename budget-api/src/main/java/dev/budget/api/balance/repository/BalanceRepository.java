package dev.budget.api.balance.repository;

import dev.budget.api.balance.entity.Balance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface BalanceRepository extends JpaRepository<Balance, UUID> {

    Optional<Balance> findFirstByAccountIdAndCardIdIsNullOrderByAsOfDesc(UUID accountId);

    Optional<Balance> findFirstByCardIdOrderByAsOfDesc(UUID cardId);
}

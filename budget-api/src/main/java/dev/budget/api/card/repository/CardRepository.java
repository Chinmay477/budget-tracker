package dev.budget.api.card.repository;

import dev.budget.api.card.enums.CardType;
import dev.budget.api.card.entity.Card;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CardRepository extends JpaRepository<Card, UUID> {

    boolean existsByAccountIdAndTypeAndLast4(UUID accountId, CardType type, String last4);

    boolean existsByAccountIdAndTypeAndActiveTrue(UUID accountId, CardType type);

    List<Card> findByAccountIdOrderByCreatedAt(UUID accountId);

    List<Card> findByAccountIdInAndTypeAndLast4(List<UUID> accountIds, CardType type, String last4);

    boolean existsByAccountIdAndTypeAndLast4AndIdNot(UUID accountId, CardType type, String last4, UUID id);

}

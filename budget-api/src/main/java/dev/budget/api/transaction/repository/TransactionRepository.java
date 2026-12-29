package dev.budget.api.transaction.repository;

import dev.budget.api.transaction.dto.TransactionWithCard;
import dev.budget.api.transaction.entity.Transaction;
import dev.budget.parser.dto.enums.EntryType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.UUID;

public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

    boolean existsByUserIdAndEmailMessageId(UUID userId, String emailMessageId);

    boolean existsByAccountIdAndRefNoAndEntryType(UUID accountId, String refNo, EntryType entryType);

    @Query("""
            select new dev.budget.api.transaction.dto.TransactionWithCard(t, c)
            from Transaction t left join Card c on c.id = t.cardId
            where t.userId = :userId
              and (:accountId is null or t.accountId = :accountId)
              and (:cardId is null or t.cardId = :cardId)
              and (:onCreditCard is null or :onCreditCard =
                   case when c.type = CREDIT and t.kind <> CARD_PAYMENT then true else false end)
            order by t.txnTime desc, t.id desc
            """)
    Slice<TransactionWithCard> search(UUID userId, UUID accountId, UUID cardId, Boolean onCreditCard, Pageable page);
}

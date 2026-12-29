package dev.budget.api.transaction.repository;

import dev.budget.api.transaction.dto.TransactionWithCard;
import dev.budget.api.transaction.entity.Transaction;
import dev.budget.api.transaction.enums.TransactionType;
import dev.budget.parser.dto.enums.EntryType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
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

    /**
     * Money in minus money out of the bank account, after the given time.
     * Credit card spends and refunds are left out, because they don't touch the bank balance.
     * A card bill has a credit card too, but it is included, because the money leaves the account.
     */
    @Query("""
            select coalesce(sum(case when t.entryType = CREDIT then t.amount else -t.amount end), 0)
            from Transaction t left join Card c on c.id = t.cardId
            where t.accountId = :accountId and t.txnTime > :after
              and (c.id is null or c.type <> CREDIT or t.kind = CARD_PAYMENT)
            """)
    BigDecimal sumAccountChange(UUID accountId, Instant after);

    /**
     * Change of a credit card's due, after the given time.
     * Spending raises it; a refund or a paid card bill lowers it.
     */
    @Query("""
            select coalesce(sum(case when t.kind = EXPENSE then t.amount else -t.amount end), 0)
            from Transaction t
            where t.cardId = :cardId and t.txnTime > :after
            """)
    BigDecimal sumCardDueChange(UUID cardId, Instant after);

    /**
     * Spending minus refunds with a card, from the given time. Paid card bills are not spending.
     */
    @Query("""
            select coalesce(sum(case when t.kind = EXPENSE then t.amount else -t.amount end), 0)
            from Transaction t
            where t.cardId = :cardId and t.txnTime >= :from and t.kind in (EXPENSE, REFUND)
            """)
    BigDecimal sumCardSpending(UUID cardId, Instant from);

    Optional<Transaction> findFirstByCardIdAndKindOrderByTxnTimeDescIdDesc(UUID cardId, TransactionType kind);
}

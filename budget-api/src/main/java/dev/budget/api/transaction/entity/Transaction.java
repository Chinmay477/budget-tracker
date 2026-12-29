package dev.budget.api.transaction.entity;

import dev.budget.api.transaction.enums.EnteredBy;
import dev.budget.api.transaction.enums.TransactionType;
import dev.budget.parser.dto.enums.EntryType;
import dev.budget.parser.dto.enums.PaymentMode;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transactions")
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Transaction {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "card_id")
    private UUID cardId;

    @Column(name = "amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false)
    private EntryType entryType;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false)
    private TransactionType kind;

    @Column(name = "txn_time", nullable = false)
    private Instant txnTime;

    @Column(name = "counterparty")
    private String counterParty;

    @Column(name = "counterparty_vpa")
    private String counterPartyVpa;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_mode", nullable = false)
    private PaymentMode paymentMode;

    @Column(name = "note")
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(name = "entered_by", nullable = false)
    private EnteredBy enteredBy;

    @Column(name = "ref_no")
    private String refNo;

    @Column(name = "email_message_id")
    private String emailMessageId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    /**
     * Changes the kind of the transaction and updates the associated card ID.
     *
     * @param kind   the new transaction type
     * @param cardId the new card ID associated with the transaction
     */
    public void changeKind(TransactionType kind, UUID cardId) {
        this.kind = kind;
        this.cardId = cardId;
    }

    /**
     * Pre persist method to set the createdAt timestamp before saving the entity.
     */
    @PrePersist
    void prePersist() {
        createdAt = Instant.now();
    }

    /**
     * Pre update method to set the updatedAt timestamp before updating the entity.
     */
    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}

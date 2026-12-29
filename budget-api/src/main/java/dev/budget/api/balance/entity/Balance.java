package dev.budget.api.balance.entity;

import dev.budget.api.transaction.enums.EnteredBy;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "balances")
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class Balance {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "card_id")
    private UUID cardId;

    @Column(name = "balance", nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "as_of", nullable = false)
    private Instant asOf;

    @Enumerated(EnumType.STRING)
    @Column(name = "entered_by", nullable = false)
    private EnteredBy enteredBy = EnteredBy.MANUAL;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * Constructor for creating a new Balance.
     *
     * @param accountId The ID of the account associated with the balance.
     * @param cardId    The ID of the card associated with the balance.
     * @param amount    The balance amount.
     * @param asOf      The timestamp representing when the balance was recorded.
     */
    public Balance(UUID accountId, UUID cardId, BigDecimal amount, Instant asOf) {
        this.accountId = accountId;
        this.cardId = cardId;
        this.amount = amount;
        this.asOf = asOf;
    }

    /**
     * Pre persist method to set the createdAt timestamp before saving the entity.
     */
    @PrePersist
    void prePersist() {
        createdAt = Instant.now();
    }

}

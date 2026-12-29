package dev.budget.api.card.entity;

import dev.budget.api.card.enums.CardType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cards")
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class Card {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    private CardType type;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "last4", nullable = false)
    private String last4;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    /**
     * Constructor for creating a new Card.
     *
     * @param accountId The ID of the account associated with the card.
     * @param type      The type of the card (e.g., debit, credit).
     * @param name      The name of the card.
     * @param last4     The last 4 digits of the card number.
     */
    public Card(UUID accountId, CardType type, String name, String last4) {
        this.accountId = accountId;
        this.type = type;
        this.name = name;
        this.last4 = last4;
    }

    /**
     * Updates the card's name, last 4 digits, and active status.
     *
     * @param name   The new name of the card.
     * @param last4  The new last 4 digits of the card number.
     * @param active The new active status of the card.
     */
    public void update(String name, String last4, boolean active) {
        this.name = name;
        this.last4 = last4;
        this.active = active;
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

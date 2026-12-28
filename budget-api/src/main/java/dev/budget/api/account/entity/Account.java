package dev.budget.api.account.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "accounts")
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class Account {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "bank_code", nullable = false)
    private String bankCode;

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
     * Constructor for creating a new Account.
     *
     * @param userId   The ID of the user associated with the account.
     * @param bankCode The bank code of the account.
     * @param name     The name of the account.
     * @param last4    The last 4 digits of the account number.
     */
    public Account(UUID userId, String bankCode, String name, String last4) {
        this.userId = userId;
        this.bankCode = bankCode;
        this.name = name;
        this.last4 = last4;
    }

    /**
     * Updates the account details.
     *
     * @param bankCode The new bank code of the account.
     * @param name     The new name of the account.
     * @param last4    The new last 4 digits of the account number.
     */
    public void update(String bankCode, String name, String last4) {
        this.bankCode = bankCode;
        this.name = name;
        this.last4 = last4;
    }

    /**
     * Pre persist method to set the createdAt timestamp before saving the entity.
     */
    @PrePersist
    void prePersist() {
        this.createdAt = Instant.now();
    }

    /**
     * Pre update method to set the updatedAt timestamp before updating the entity.
     */
    @PreUpdate
    void preUpdate() {
        this.updatedAt = Instant.now();
    }

}

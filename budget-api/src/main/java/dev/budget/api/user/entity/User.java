package dev.budget.api.user.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class User {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "email", nullable = false)
    private String email;

    @Column(name = "password_hash")
    @JsonIgnore
    private String passwordHash;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    /**
     * Constructor for creating a new User.
     *
     * @param name         The name of the user.
     * @param email        The email of the user.
     * @param passwordHash The hashed password of the user.
     */
    public User(String name, String email, String passwordHash) {
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    /**
     * Updates the user's name and email.
     *
     * @param name  The new name of the user.
     * @param email The new email of the user.
     */
    public void update(String name, String email) {
        this.name = name;
        this.email = email;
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

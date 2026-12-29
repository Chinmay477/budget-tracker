package dev.budget.api.transaction.entity;

import dev.budget.api.transaction.enums.ReviewStatus;
import dev.budget.api.transaction.enums.UnparsedReason;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "unparsed_emails")
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class UnparsedEmail {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "email_message_id", nullable = false)
    private String emailMessageId;

    @Column(name = "sender", nullable = false)
    private String sender;

    @Column(name = "subject")
    private String subject;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false)
    private UnparsedReason reason;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ReviewStatus status = ReviewStatus.PENDING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * Pre persist method to set the createdAt timestamp before saving the entity.
     */
    @PrePersist
    void prePersist() {
        createdAt = Instant.now();
    }
}

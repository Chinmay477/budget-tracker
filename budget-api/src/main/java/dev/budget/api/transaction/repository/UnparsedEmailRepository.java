package dev.budget.api.transaction.repository;

import dev.budget.api.transaction.entity.UnparsedEmail;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface UnparsedEmailRepository extends JpaRepository<UnparsedEmail, UUID> {

    boolean existsByUserIdAndEmailMessageId(UUID userId, String emailMessageId);

}

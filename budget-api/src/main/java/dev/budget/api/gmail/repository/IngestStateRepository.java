package dev.budget.api.gmail.repository;

import dev.budget.api.gmail.entity.IngestState;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface IngestStateRepository extends JpaRepository<IngestState, UUID> {
}

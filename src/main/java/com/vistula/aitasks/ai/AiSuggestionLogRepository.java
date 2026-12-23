package com.vistula.aitasks.ai;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AiSuggestionLogRepository extends JpaRepository<AiSuggestionLog, Long> {
    Optional<AiSuggestionLog> findByIdAndOwnerId(Long id, Long ownerId);
}

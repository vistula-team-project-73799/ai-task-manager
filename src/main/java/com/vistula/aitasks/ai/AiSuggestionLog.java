package com.vistula.aitasks.ai;

import com.vistula.aitasks.model.User;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "ai_suggestions")
public class AiSuggestionLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(name = "input_title", nullable = false)
    private String inputTitle;

    @Column(nullable = false)
    private String source;

    @Column(name = "fallback_reason")
    private String fallbackReason;

    @Column(name = "suggested_category")
    private String suggestedCategory;

    @Column(name = "suggested_priority", nullable = false)
    private String suggestedPriority;

    @Column(name = "subtask_count", nullable = false)
    private int subtaskCount;

    @Column(name = "latency_ms", nullable = false)
    private long latencyMs;

    private Boolean accepted;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected AiSuggestionLog() {
    }

    public AiSuggestionLog(User owner, String inputTitle, String source, String fallbackReason,
                           Suggestion suggestion, long latencyMs) {
        this.owner = owner;
        this.inputTitle = inputTitle;
        this.source = source;
        this.fallbackReason = fallbackReason;
        this.suggestedCategory = suggestion.category();
        this.suggestedPriority = suggestion.priority().name();
        this.subtaskCount = suggestion.subtasks().size();
        this.latencyMs = latencyMs;
    }

    public Long getId() { return id; }
    public Boolean getAccepted() { return accepted; }
    public void setAccepted(Boolean accepted) { this.accepted = accepted; }
}

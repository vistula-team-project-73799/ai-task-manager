package com.vistula.aitasks.ai;

import com.vistula.aitasks.model.Priority;

import java.util.List;

// source = "AI" or "RULES"; fallbackReason explains why the rules were used
public record SuggestionResponse(
        Long suggestionId,
        String source,
        String fallbackReason,
        Long categoryId,
        String categoryName,
        Priority priority,
        List<String> subtasks,
        String reason,
        long latencyMs) {
}

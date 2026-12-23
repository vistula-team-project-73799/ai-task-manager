package com.vistula.aitasks.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.vistula.aitasks.model.Priority;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// Never trust model output: check every field before it reaches the user or the database.
public final class SuggestionValidator {

    static final int MAX_SUBTASKS = 6;
    static final int MAX_SUBTASK_LENGTH = 200;
    static final int MAX_REASON_LENGTH = 300;

    private SuggestionValidator() {
    }

    public static Suggestion validate(JsonNode json, List<String> allowedCategories) {
        if (json == null || !json.isObject()) {
            throw new AiUnavailableException("AI output is not a JSON object");
        }

        // category: must be exactly one of ours (compared without case), or null
        String category = null;
        JsonNode categoryNode = json.get("category");
        if (categoryNode != null && !categoryNode.isNull()) {
            String wanted = categoryNode.asText().trim();
            category = allowedCategories.stream()
                    .filter(c -> c.equalsIgnoreCase(wanted))
                    .findFirst()
                    .orElseThrow(() -> new AiUnavailableException("AI returned unknown category: " + wanted));
        }

        // priority: must be LOW, MEDIUM or HIGH
        JsonNode priorityNode = json.get("priority");
        if (priorityNode == null || !priorityNode.isTextual()) {
            throw new AiUnavailableException("AI output has no priority");
        }
        Priority priority;
        try {
            priority = Priority.valueOf(priorityNode.asText().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new AiUnavailableException("AI returned invalid priority: " + priorityNode.asText());
        }

        // subtasks: optional list of short non-empty strings, at most MAX_SUBTASKS
        List<String> subtasks = new ArrayList<>();
        JsonNode subtaskNode = json.get("subtasks");
        if (subtaskNode != null && !subtaskNode.isNull()) {
            if (!subtaskNode.isArray()) {
                throw new AiUnavailableException("AI subtasks is not a list");
            }
            for (JsonNode item : subtaskNode) {
                String text = item.asText().trim();
                if (!text.isEmpty() && text.length() <= MAX_SUBTASK_LENGTH && subtasks.size() < MAX_SUBTASKS) {
                    subtasks.add(text);
                }
            }
        }

        String reason = json.hasNonNull("reason") ? json.get("reason").asText().trim() : "";
        if (reason.length() > MAX_REASON_LENGTH) {
            reason = reason.substring(0, MAX_REASON_LENGTH);
        }
        return new Suggestion(category, priority, List.copyOf(subtasks), reason);
    }
}

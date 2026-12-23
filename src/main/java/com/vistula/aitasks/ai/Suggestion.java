package com.vistula.aitasks.ai;

import com.vistula.aitasks.model.Priority;

import java.util.List;

// One suggestion for a task, produced either by Claude or by the rule-based fallback.
public record Suggestion(String category, Priority priority, List<String> subtasks, String reason) {
}

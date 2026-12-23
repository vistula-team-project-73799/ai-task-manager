package com.vistula.aitasks.ai;

import com.vistula.aitasks.model.Priority;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Deterministic fallback and baseline: simple keyword rules, no network, always available.
@Component
public class RuleBasedSuggester implements TaskSuggester {

    // checked in this order; the first category with a matching keyword wins
    private static final Map<String, List<String>> CATEGORY_KEYWORDS = new LinkedHashMap<>();

    static {
        CATEGORY_KEYWORDS.put("Study", List.of("exam", "study", "homework", "assignment", "lecture", "course",
                "thesis", "quiz", "lab", "read chapter", "university"));
        CATEGORY_KEYWORDS.put("Work", List.of("meeting", "client", "report", "deploy", "invoice", "project",
                "presentation", "email", "deadline", "bug"));
        CATEGORY_KEYWORDS.put("Health", List.of("doctor", "gym", "run", "workout", "dentist", "medicine",
                "sleep", "training"));
        CATEGORY_KEYWORDS.put("Shopping", List.of("buy", "shop", "order", "groceries", "milk", "store"));
        CATEGORY_KEYWORDS.put("Finance", List.of("pay", "bill", "rent", "tax", "bank", "budget", "salary"));
    }

    private static final List<String> HIGH_WORDS = List.of("urgent", "asap", "today", "tomorrow", "exam",
            "deadline", "important", "immediately");
    private static final List<String> LOW_WORDS = List.of("someday", "maybe", "later", "optional", "nice to have");

    @Override
    public Suggestion suggest(String title, String description, List<String> allowedCategories) {
        String text = (title + " " + (description == null ? "" : description)).toLowerCase(Locale.ROOT);

        String category = CATEGORY_KEYWORDS.entrySet().stream()
                .filter(entry -> entry.getValue().stream().anyMatch(text::contains))
                .map(Map.Entry::getKey)
                .filter(allowedCategories::contains)
                .findFirst()
                .orElse(allowedCategories.contains("Personal") ? "Personal" : null);

        Priority priority = Priority.MEDIUM;
        if (HIGH_WORDS.stream().anyMatch(text::contains)) {
            priority = Priority.HIGH;
        } else if (LOW_WORDS.stream().anyMatch(text::contains)) {
            priority = Priority.LOW;
        }

        List<String> subtasks = switch (category == null ? "" : category) {
            case "Study" -> List.of("Collect the materials", "Make a short plan", "Do a practice run");
            case "Work" -> List.of("Clarify the goal", "Prepare a first version", "Ask for feedback");
            case "Shopping" -> List.of("Write the shopping list", "Check the budget");
            default -> List.of();
        };
        return new Suggestion(category, priority, subtasks, "Keyword rules");
    }
}

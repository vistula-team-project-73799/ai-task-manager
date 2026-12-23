package com.vistula.aitasks.ai;

import com.vistula.aitasks.model.Priority;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// Plain unit tests: no Spring, no database, no network
class RuleBasedSuggesterTest {

    private static final List<String> CATEGORIES = List.of("Finance", "Health", "Personal", "Shopping", "Study", "Work");
    private final RuleBasedSuggester rules = new RuleBasedSuggester();

    @Test
    void examTomorrowIsUrgentStudy() {
        Suggestion s = rules.suggest("Prepare for the exam tomorrow", null, CATEGORIES);
        assertEquals("Study", s.category());
        assertEquals(Priority.HIGH, s.priority());
        assertFalse(s.subtasks().isEmpty());
    }

    @Test
    void maybeBuyMilkIsLowShopping() {
        Suggestion s = rules.suggest("Maybe buy milk", "", CATEGORIES);
        assertEquals("Shopping", s.category());
        assertEquals(Priority.LOW, s.priority());
    }

    @Test
    void unknownTextFallsBackToPersonalMedium() {
        Suggestion s = rules.suggest("Call grandma", null, CATEGORIES);
        assertEquals("Personal", s.category());
        assertEquals(Priority.MEDIUM, s.priority());
        assertTrue(s.subtasks().isEmpty());
    }

    @Test
    void neverReturnsACategoryOutsideTheAllowedList() {
        Suggestion s = rules.suggest("Exam tomorrow", null, List.of("Work"));
        assertNull(s.category());
    }
}

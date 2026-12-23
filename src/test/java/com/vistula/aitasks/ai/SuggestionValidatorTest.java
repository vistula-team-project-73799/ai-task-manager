package com.vistula.aitasks.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vistula.aitasks.model.Priority;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SuggestionValidatorTest {

    private static final List<String> CATEGORIES = List.of("Study", "Work", "Personal");
    private final ObjectMapper mapper = new ObjectMapper();

    private JsonNode json(String text) throws Exception {
        return mapper.readTree(text);
    }

    @Test
    void validOutputIsAccepted() throws Exception {
        Suggestion s = SuggestionValidator.validate(json("""
                {"category":"study","priority":"high","subtasks":["Read notes"," Solve tasks "],"reason":"Exam soon"}
                """), CATEGORIES);
        assertEquals("Study", s.category());          // normalised to our spelling
        assertEquals(Priority.HIGH, s.priority());
        assertEquals(List.of("Read notes", "Solve tasks"), s.subtasks());
    }

    @Test
    void unknownCategoryIsRejected() {
        assertThrows(AiUnavailableException.class, () -> SuggestionValidator.validate(
                json("{\"category\":\"Gaming\",\"priority\":\"LOW\",\"subtasks\":[]}"), CATEGORIES));
    }

    @Test
    void invalidOrMissingPriorityIsRejected() {
        assertThrows(AiUnavailableException.class, () -> SuggestionValidator.validate(
                json("{\"category\":\"Work\",\"priority\":\"URGENT\"}"), CATEGORIES));
        assertThrows(AiUnavailableException.class, () -> SuggestionValidator.validate(
                json("{\"category\":\"Work\"}"), CATEGORIES));
    }

    @Test
    void tooManyAndEmptySubtasksAreTrimmed() throws Exception {
        Suggestion s = SuggestionValidator.validate(json("""
                {"category":"Work","priority":"LOW","subtasks":["a","","b","c","d","e","f","g"]}
                """), CATEGORIES);
        assertEquals(SuggestionValidator.MAX_SUBTASKS, s.subtasks().size());
        assertFalse(s.subtasks().contains(""));
    }

    @Test
    void nonObjectIsRejected() {
        assertThrows(AiUnavailableException.class, () -> SuggestionValidator.validate(json("[1,2]"), CATEGORIES));
        assertThrows(AiUnavailableException.class, () -> SuggestionValidator.validate(null, CATEGORIES));
    }
}

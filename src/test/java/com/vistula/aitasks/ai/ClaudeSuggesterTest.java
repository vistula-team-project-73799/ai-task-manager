package com.vistula.aitasks.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vistula.aitasks.model.Priority;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

// The real ClaudeSuggester against a fake HTTP server: no network, no API costs.
class ClaudeSuggesterTest {

    private static final List<String> CATEGORIES = List.of("Study", "Work", "Personal");
    private MockRestServiceServer server;
    private ClaudeSuggester claude;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.example.test");
        server = MockRestServiceServer.bindTo(builder).build();
        claude = new ClaudeSuggester(builder.build(), new ObjectMapper(), "test-key", "test-model");
    }

    @Test
    void sendsKeyAndSchemaAndParsesToolUseAnswer() {
        server.expect(requestTo("https://api.example.test/v1/messages"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-api-key", "test-key"))
                .andExpect(header("anthropic-version", "2023-06-01"))
                .andExpect(jsonPath("$.tool_choice.name").value("suggest_task"))
                .andExpect(jsonPath("$.tools[0].input_schema.properties.category.enum[0]").value("Study"))
                .andRespond(withSuccess("""
                        {"content":[{"type":"tool_use","name":"suggest_task",
                          "input":{"category":"Study","priority":"HIGH",
                                   "subtasks":["Revise lecture 5","Solve past exam"],"reason":"Exam is close"}}]}
                        """, MediaType.APPLICATION_JSON));

        Suggestion s = claude.suggest("Exam on Friday", null, CATEGORIES);

        assertEquals("Study", s.category());
        assertEquals(Priority.HIGH, s.priority());
        assertEquals(2, s.subtasks().size());
        server.verify();
    }

    @Test
    void serverErrorBecomesAiUnavailable() {
        server.expect(requestTo("https://api.example.test/v1/messages"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        assertThrows(AiUnavailableException.class, () -> claude.suggest("X", null, CATEGORIES));
    }

    @Test
    void answerWithoutToolUseBecomesAiUnavailable() {
        server.expect(requestTo("https://api.example.test/v1/messages"))
                .andRespond(withSuccess("{\"content\":[{\"type\":\"text\",\"text\":\"Hello\"}]}",
                        MediaType.APPLICATION_JSON));
        assertThrows(AiUnavailableException.class, () -> claude.suggest("X", null, CATEGORIES));
    }

    @Test
    void invalidModelOutputBecomesAiUnavailable() {
        server.expect(requestTo("https://api.example.test/v1/messages"))
                .andRespond(withSuccess("""
                        {"content":[{"type":"tool_use","name":"suggest_task",
                          "input":{"category":"Gaming","priority":"HIGH","subtasks":[]}}]}
                        """, MediaType.APPLICATION_JSON));
        assertThrows(AiUnavailableException.class, () -> claude.suggest("X", null, CATEGORIES));
    }

    @Test
    void withoutKeyItIsDisabled() {
        ClaudeSuggester disabled = new ClaudeSuggester(RestClient.create(), new ObjectMapper(), "", "m");
        assertFalse(disabled.isEnabled());
        assertThrows(AiUnavailableException.class, () -> disabled.suggest("X", null, CATEGORIES));
    }
}

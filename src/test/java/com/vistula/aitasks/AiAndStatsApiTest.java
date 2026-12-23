package com.vistula.aitasks;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Tests run without an API key, so the AI is disabled and the rule-based fallback answers.
@SpringBootTest
@AutoConfigureMockMvc
class AiAndStatsApiTest extends ApiTestSupport {

    private long suggest(String auth, String title) throws Exception {
        String body = mvc.perform(post("/api/ai/suggest").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"" + title + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.suggestionId");
        return id.longValue();
    }

    @Test
    void withoutApiKeyTheRulesAnswerAndExplainWhy() throws Exception {
        String auth = registerAndGetAuth();
        mvc.perform(post("/api/ai/suggest").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Exam tomorrow\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("RULES"))
                .andExpect(jsonPath("$.fallbackReason", containsString("AI disabled")))
                .andExpect(jsonPath("$.categoryName").value("Study"))
                .andExpect(jsonPath("$.categoryId", notNullValue()))
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    void suggestNeedsTitleAndToken() throws Exception {
        mvc.perform(post("/api/ai/suggest").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"x\"}"))
                .andExpect(status().isUnauthorized());
        String auth = registerAndGetAuth();
        mvc.perform(post("/api/ai/suggest").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void feedbackIsStoredAndOnlyForTheOwner() throws Exception {
        String anna = registerAndGetAuth();
        String piotr = registerAndGetAuth();
        long id = suggest(anna, "Buy milk");

        mvc.perform(post("/api/ai/suggestions/" + id + "/feedback").header("Authorization", piotr)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"accepted\":true}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/ai/suggestions/" + id + "/feedback").header("Authorization", anna)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"accepted\":true}"))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/stats").header("Authorization", anna))
                .andExpect(jsonPath("$.aiSuggestions[0].source").value("RULES"))
                .andExpect(jsonPath("$.aiSuggestions[0].accepted").value(1))
                .andExpect(jsonPath("$.aiSuggestions[0].acceptanceRate").value(100.0));
    }

    @Test
    void statsCountOnlyMyTasksWithSqlAggregation() throws Exception {
        String auth = registerAndGetAuth();
        String other = registerAndGetAuth();
        createTask(other, "{\"title\":\"Not mine\"}");

        createTask(auth, "{\"title\":\"A\",\"categoryId\":1,\"priority\":\"HIGH\",\"dueDate\":\"2020-01-01\"}");
        createTask(auth, "{\"title\":\"B\",\"categoryId\":1,\"priority\":\"LOW\"}");
        long done = createTask(auth, "{\"title\":\"C\",\"priority\":\"HIGH\"}");
        createTask(auth, "{\"title\":\"D\",\"priority\":\"MEDIUM\",\"dueDate\":\"2099-01-01\"}");
        mvc.perform(patch("/api/tasks/" + done + "/status").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DONE\"}"));

        mvc.perform(get("/api/stats").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.total").value(4))
                .andExpect(jsonPath("$.summary.done").value(1))
                .andExpect(jsonPath("$.summary.todo").value(3))
                .andExpect(jsonPath("$.summary.overdue").value(1))
                .andExpect(jsonPath("$.summary.completionRate").value(25.0))
                // two tasks in category 1, two without category; sorted by total
                .andExpect(jsonPath("$.byCategory", hasSize(2)))
                .andExpect(jsonPath("$.byCategory[*].category", hasItem("No category")))
                // HIGH first, then MEDIUM, then LOW
                .andExpect(jsonPath("$.byPriority[0].priority").value("HIGH"))
                .andExpect(jsonPath("$.byPriority[0].total").value(2))
                .andExpect(jsonPath("$.byPriority[0].open").value(1))
                .andExpect(jsonPath("$.byPriority[2].priority").value("LOW"));
    }

    @Test
    void statsOfNewUserAreZero() throws Exception {
        String auth = registerAndGetAuth();
        mvc.perform(get("/api/stats").header("Authorization", auth))
                .andExpect(jsonPath("$.summary.total").value(0))
                .andExpect(jsonPath("$.summary.completionRate").value(0.0))
                .andExpect(jsonPath("$.byCategory", hasSize(0)))
                .andExpect(jsonPath("$.aiSuggestions", hasSize(0)));
    }
}

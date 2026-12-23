package com.vistula.aitasks;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class TaskApiTest extends ApiTestSupport {

    @Test
    void createTaskReturns201WithLocationAndDefaults() throws Exception {
        String auth = registerAndGetAuth();
        mvc.perform(post("/api/tasks").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"  Prepare exam  \",\"categoryId\":1}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/tasks/")))
                .andExpect(jsonPath("$.title").value("Prepare exam"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.categoryName", not(emptyOrNullString())));
    }

    @Test
    void createTaskWithSubtasksStoresThemInOrder() throws Exception {
        String auth = registerAndGetAuth();
        long id = createTask(auth, "{\"title\":\"Trip\",\"subtasks\":[\"Book train\",\"Pack bag\"]}");
        mvc.perform(get("/api/tasks/" + id).header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtasks", hasSize(2)))
                .andExpect(jsonPath("$.subtasks[0].title").value("Book train"))
                .andExpect(jsonPath("$.subtasks[0].done").value(false));
    }

    @Test
    void blankTitleReturns400AndCreatesNothing() throws Exception {
        String auth = registerAndGetAuth();
        mvc.perform(post("/api/tasks").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").value("title is required"));
        // negative test: check the side effect too, not only the response
        mvc.perform(get("/api/tasks").header("Authorization", auth))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void unknownCategoryReturns400() throws Exception {
        String auth = registerAndGetAuth();
        mvc.perform(post("/api/tasks").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"X\",\"categoryId\":999}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Category 999 does not exist"));
    }

    @Test
    void invalidEnumAndInvalidIdReturn400() throws Exception {
        String auth = registerAndGetAuth();
        mvc.perform(post("/api/tasks").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"X\",\"priority\":\"URGENT\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/tasks/abc").header("Authorization", auth))
                .andExpect(status().isBadRequest());
    }

    @Test
    void userCannotSeeOrChangeAnotherUsersTask() throws Exception {
        String anna = registerAndGetAuth();
        String piotr = registerAndGetAuth();
        long annasTask = createTask(anna, "{\"title\":\"Anna's secret task\"}");

        // authorization: Piotr is logged in, but the task is not his -> 404, nothing is leaked
        mvc.perform(get("/api/tasks/" + annasTask).header("Authorization", piotr))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/tasks/" + annasTask).header("Authorization", piotr))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/tasks").header("Authorization", piotr))
                .andExpect(jsonPath("$", hasSize(0)));

        // the task still exists for Anna
        mvc.perform(get("/api/tasks/" + annasTask).header("Authorization", anna))
                .andExpect(status().isOk());
    }

    @Test
    void updateReplacesFieldsAndStatusCanBeChanged() throws Exception {
        String auth = registerAndGetAuth();
        long id = createTask(auth, "{\"title\":\"Old\",\"priority\":\"LOW\"}");
        mvc.perform(put("/api/tasks/" + id).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"New\",\"priority\":\"HIGH\",\"categoryId\":2,\"dueDate\":\"2030-01-31\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("New"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.dueDate").value("2030-01-31"));
        mvc.perform(patch("/api/tasks/" + id + "/status").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));
    }

    @Test
    void pastDueDateIsOverdueUntilDone() throws Exception {
        String auth = registerAndGetAuth();
        long id = createTask(auth, "{\"title\":\"Late\",\"dueDate\":\"2020-01-01\"}");
        mvc.perform(get("/api/tasks/" + id).header("Authorization", auth))
                .andExpect(jsonPath("$.overdue").value(true));
        mvc.perform(patch("/api/tasks/" + id + "/status").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DONE\"}"))
                .andExpect(jsonPath("$.overdue").value(false));
    }

    @Test
    void deleteReturns204AndTaskIsGone() throws Exception {
        String auth = registerAndGetAuth();
        long id = createTask(auth, "{\"title\":\"Temporary\",\"subtasks\":[\"a\"]}");
        mvc.perform(delete("/api/tasks/" + id).header("Authorization", auth))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/tasks/" + id).header("Authorization", auth))
                .andExpect(status().isNotFound());
    }

    @Test
    void filtersByStatusPriorityCategoryAndText() throws Exception {
        String auth = registerAndGetAuth();
        createTask(auth, "{\"title\":\"Read chapter 3\",\"priority\":\"HIGH\",\"categoryId\":1}");
        createTask(auth, "{\"title\":\"Buy milk\",\"priority\":\"LOW\"}");
        long done = createTask(auth, "{\"title\":\"Read article\",\"priority\":\"HIGH\"}");
        mvc.perform(patch("/api/tasks/" + done + "/status").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DONE\"}"));

        mvc.perform(get("/api/tasks?priority=HIGH").header("Authorization", auth))
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/tasks?priority=HIGH&status=TODO").header("Authorization", auth))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Read chapter 3"));
        mvc.perform(get("/api/tasks?q=READ").header("Authorization", auth))
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/tasks?categoryId=1").header("Authorization", auth))
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void subtasksCanBeAddedCompletedAndDeleted() throws Exception {
        String auth = registerAndGetAuth();
        long id = createTask(auth, "{\"title\":\"Project\"}");
        mvc.perform(post("/api/tasks/" + id + "/subtasks").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Write README\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subtasks", hasSize(1)));
        String body = mvc.perform(get("/api/tasks/" + id).header("Authorization", auth))
                .andReturn().getResponse().getContentAsString();
        Number subtaskId = com.jayway.jsonpath.JsonPath.read(body, "$.subtasks[0].id");

        mvc.perform(patch("/api/tasks/" + id + "/subtasks/" + subtaskId).header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"done\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtasks[0].done").value(true));
        mvc.perform(delete("/api/tasks/" + id + "/subtasks/" + subtaskId).header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtasks", hasSize(0)));
    }

    @Test
    void categoriesAreSeededByMigration() throws Exception {
        String auth = registerAndGetAuth();
        mvc.perform(get("/api/categories").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[*].name", hasItems("Study", "Work", "Personal")));
    }
}

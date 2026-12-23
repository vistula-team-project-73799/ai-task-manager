package com.vistula.aitasks.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

// Asks Claude for a suggestion. Uses "tool use" so the model must answer with JSON
// that follows our schema; the result is still validated by SuggestionValidator.
@Component
public class ClaudeSuggester implements TaskSuggester {

    static final String TOOL_NAME = "suggest_task";
    private static final String SYSTEM_PROMPT = """
            You help students organise their to-do list. For the given task, choose the best category \
            from the allowed list, a priority (LOW, MEDIUM or HIGH) and up to 5 short, concrete subtasks \
            (each a few words, written as actions). Use HIGH only for urgent or important tasks with a near deadline. \
            Give a one-sentence reason. Always answer by calling the suggest_task tool.""";

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;

    public ClaudeSuggester(@Qualifier("anthropicRestClient") RestClient restClient,
                           ObjectMapper objectMapper,
                           @Value("${app.ai.api-key}") String apiKey,
                           @Value("${app.ai.model}") String model) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
    }

    public boolean isEnabled() {
        return !apiKey.isEmpty();
    }

    @Override
    public Suggestion suggest(String title, String description, List<String> allowedCategories) {
        if (!isEnabled()) {
            throw new AiUnavailableException("AI disabled (no API key)");
        }
        ObjectNode request = buildRequest(title, description, allowedCategories);
        JsonNode response;
        try {
            response = restClient.post()
                    .uri("/v1/messages")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", "2023-06-01")
                    .body(request)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException e) {
            // 4xx/5xx, timeout, network error
            throw new AiUnavailableException("AI request failed: " + e.getClass().getSimpleName(), e);
        }
        return SuggestionValidator.validate(extractToolInput(response), allowedCategories);
    }

    // the model's answer is the "input" of the tool_use block
    private static JsonNode extractToolInput(JsonNode response) {
        if (response == null || !response.path("content").isArray()) {
            throw new AiUnavailableException("AI response has no content");
        }
        for (JsonNode block : response.get("content")) {
            if ("tool_use".equals(block.path("type").asText()) && TOOL_NAME.equals(block.path("name").asText())) {
                return block.get("input");
            }
        }
        throw new AiUnavailableException("AI did not return a suggestion");
    }

    ObjectNode buildRequest(String title, String description, List<String> allowedCategories) {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("model", model);
        root.put("max_tokens", 500);
        root.put("system", SYSTEM_PROMPT);

        // JSON schema of the answer
        ObjectNode schema = root.objectNode();
        schema.put("type", "object");
        ObjectNode props = schema.putObject("properties");
        ObjectNode category = props.putObject("category");
        category.put("type", "string");
        ArrayNode categoryEnum = category.putArray("enum");
        allowedCategories.forEach(categoryEnum::add);
        ObjectNode priority = props.putObject("priority");
        priority.put("type", "string");
        priority.putArray("enum").add("LOW").add("MEDIUM").add("HIGH");
        ObjectNode subtasks = props.putObject("subtasks");
        subtasks.put("type", "array");
        subtasks.put("maxItems", 5);
        subtasks.putObject("items").put("type", "string");
        props.putObject("reason").put("type", "string");
        schema.putArray("required").add("category").add("priority").add("subtasks").add("reason");

        ObjectNode tool = root.putArray("tools").addObject();
        tool.put("name", TOOL_NAME);
        tool.put("description", "Return the suggested category, priority and subtasks for a task.");
        tool.set("input_schema", schema);

        ObjectNode toolChoice = root.putObject("tool_choice");
        toolChoice.put("type", "tool");
        toolChoice.put("name", TOOL_NAME);

        String userText = "Task title: " + title + "\nDescription: "
                + (description == null || description.isBlank() ? "(none)" : description);
        ObjectNode message = root.putArray("messages").addObject();
        message.put("role", "user");
        message.put("content", userText);
        return root;
    }
}

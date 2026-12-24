package com.vistula.aitasks.ai;

import com.vistula.aitasks.exception.ApiException;
import com.vistula.aitasks.model.Category;
import com.vistula.aitasks.repository.CategoryRepository;
import com.vistula.aitasks.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// Tries Claude first; if it is disabled, slow, failing or returns invalid output,
// the rule-based suggester answers instead. The user always gets a suggestion.
// Nothing is saved as a task here: the user reviews the suggestion first.
@Service
public class SuggestionService {

    private static final Logger log = LoggerFactory.getLogger(SuggestionService.class);

    private final ClaudeSuggester claude;
    private final RuleBasedSuggester rules;
    private final CategoryRepository categoryRepository;
    private final AiSuggestionLogRepository logRepository;
    private final UserRepository userRepository;

    public SuggestionService(ClaudeSuggester claude, RuleBasedSuggester rules, CategoryRepository categoryRepository,
                             AiSuggestionLogRepository logRepository, UserRepository userRepository) {
        this.claude = claude;
        this.rules = rules;
        this.categoryRepository = categoryRepository;
        this.logRepository = logRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public SuggestionResponse suggest(SuggestRequest request, Long ownerId) {
        List<Category> categories = categoryRepository.findAllByOrderByNameAsc();
        List<String> names = categories.stream().map(Category::getName).toList();
        String title = request.title().trim();

        long start = System.nanoTime();
        Suggestion suggestion;
        String source;
        String fallbackReason = null;
        try {
            suggestion = claude.suggest(title, request.description(), names);
            source = "AI";
        } catch (AiUnavailableException e) {
            log.warn("AI suggestion not used: {}", e.getMessage());
            fallbackReason = truncate(e.getMessage(), 300);
            suggestion = rules.suggest(title, request.description(), names);
            source = "RULES";
        }
        long latencyMs = (System.nanoTime() - start) / 1_000_000;

        AiSuggestionLog saved = logRepository.save(new AiSuggestionLog(userRepository.getReferenceById(ownerId),
                title, source, fallbackReason, suggestion, latencyMs));

        String categoryName = suggestion.category();
        Long categoryId = categoryName == null ? null : categories.stream()
                .filter(c -> c.getName().equalsIgnoreCase(categoryName))
                .map(Category::getId)
                .findFirst().orElse(null);
        return new SuggestionResponse(saved.getId(), source, fallbackReason, categoryId, categoryName,
                suggestion.priority(), suggestion.subtasks(), suggestion.reason(), latencyMs);
    }

    // the client reports whether the user applied (true) or dismissed (false) the suggestion
    @Transactional
    public void feedback(Long suggestionId, boolean accepted, Long ownerId) {
        AiSuggestionLog entry = logRepository.findByIdAndOwnerId(suggestionId, ownerId)
                .orElseThrow(() -> ApiException.notFound("Suggestion " + suggestionId + " not found"));
        entry.setAccepted(accepted);
    }

    private static String truncate(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() <= max ? text : text.substring(0, max);
    }
}

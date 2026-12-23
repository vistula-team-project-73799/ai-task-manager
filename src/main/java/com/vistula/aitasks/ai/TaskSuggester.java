package com.vistula.aitasks.ai;

import java.util.List;

// Two implementations: ClaudeSuggester (AI) and RuleBasedSuggester (keywords).
public interface TaskSuggester {

    /**
     * @param allowedCategories the only category names the result may use
     * @throws AiUnavailableException if no valid suggestion can be produced
     */
    Suggestion suggest(String title, String description, List<String> allowedCategories);
}

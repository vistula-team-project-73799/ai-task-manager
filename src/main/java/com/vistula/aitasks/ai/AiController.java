package com.vistula.aitasks.ai;

import com.vistula.aitasks.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final SuggestionService suggestionService;

    public AiController(SuggestionService suggestionService) {
        this.suggestionService = suggestionService;
    }

    // POST /api/ai/suggest {"title": "...", "description": "..."}
    @PostMapping("/suggest")
    public SuggestionResponse suggest(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SuggestRequest request) {
        return suggestionService.suggest(request, CurrentUser.id(jwt));
    }

    // POST /api/ai/suggestions/5/feedback {"accepted": true}
    @PostMapping("/suggestions/{id}/feedback")
    public ResponseEntity<Void> feedback(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                         @Valid @RequestBody FeedbackRequest request) {
        suggestionService.feedback(id, request.accepted(), CurrentUser.id(jwt));
        return ResponseEntity.noContent().build();
    }
}

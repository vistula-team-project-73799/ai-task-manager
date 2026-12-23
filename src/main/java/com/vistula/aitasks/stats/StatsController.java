package com.vistula.aitasks.stats;

import com.vistula.aitasks.security.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StatsController {

    private final StatsRepository statsRepository;

    public StatsController(StatsRepository statsRepository) {
        this.statsRepository = statsRepository;
    }

    // GET /api/stats -> numbers for the logged-in user only
    @GetMapping("/api/stats")
    @Transactional(readOnly = true)
    public StatsResponse stats(@AuthenticationPrincipal Jwt jwt) {
        long ownerId = CurrentUser.id(jwt);
        return new StatsResponse(
                statsRepository.summary(ownerId),
                statsRepository.byCategory(ownerId),
                statsRepository.byPriority(ownerId),
                statsRepository.aiSuggestions(ownerId));
    }
}

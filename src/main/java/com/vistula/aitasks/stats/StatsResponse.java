package com.vistula.aitasks.stats;

import java.util.List;

public record StatsResponse(Summary summary, List<CategoryStat> byCategory, List<PriorityStat> byPriority,
                            List<AiStat> aiSuggestions) {

    public record Summary(long total, long todo, long inProgress, long done, long overdue, double completionRate) {
    }

    public record CategoryStat(String category, long total, long done) {
    }

    public record PriorityStat(String priority, long total, long open) {
    }

    // acceptanceRate = accepted / (accepted + rejected); null when there is no feedback yet
    public record AiStat(String source, long total, long accepted, long rejected, Double acceptanceRate,
                         double avgLatencyMs) {
    }
}

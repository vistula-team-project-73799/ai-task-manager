package com.vistula.aitasks.stats;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

// Hand-written SQL (aggregation with GROUP BY, CASE, LEFT JOIN) through JdbcTemplate.
// Every query is limited to one owner: users never see other users' numbers.
// The same SQL runs on PostgreSQL (production) and H2 (tests).
@Repository
public class StatsRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public StatsRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public StatsResponse.Summary summary(long ownerId) {
        String sql = """
                select count(*) as total,
                       coalesce(sum(case when status = 'TODO' then 1 else 0 end), 0)        as todo,
                       coalesce(sum(case when status = 'IN_PROGRESS' then 1 else 0 end), 0) as in_progress,
                       coalesce(sum(case when status = 'DONE' then 1 else 0 end), 0)        as done,
                       coalesce(sum(case when due_date < current_date and status <> 'DONE'
                                         then 1 else 0 end), 0)                            as overdue
                from atm.tasks
                where owner_id = :ownerId
                """;
        return jdbc.queryForObject(sql, owner(ownerId), (rs, row) -> {
            long total = rs.getLong("total");
            long done = rs.getLong("done");
            double rate = total == 0 ? 0.0 : Math.round(1000.0 * done / total) / 10.0; // percent, 1 decimal
            return new StatsResponse.Summary(total, rs.getLong("todo"), rs.getLong("in_progress"), done,
                    rs.getLong("overdue"), rate);
        });
    }

    public List<StatsResponse.CategoryStat> byCategory(long ownerId) {
        String sql = """
                select coalesce(c.name, 'No category') as category,
                       count(t.id) as total,
                       coalesce(sum(case when t.status = 'DONE' then 1 else 0 end), 0) as done
                from atm.tasks t
                left join atm.categories c on c.id = t.category_id
                where t.owner_id = :ownerId
                group by c.name
                order by total desc, category
                """;
        return jdbc.query(sql, owner(ownerId), (rs, row) ->
                new StatsResponse.CategoryStat(rs.getString("category"), rs.getLong("total"), rs.getLong("done")));
    }

    public List<StatsResponse.PriorityStat> byPriority(long ownerId) {
        String sql = """
                select priority,
                       count(*) as total,
                       coalesce(sum(case when status <> 'DONE' then 1 else 0 end), 0) as open_tasks
                from atm.tasks
                where owner_id = :ownerId
                group by priority
                order by case priority when 'HIGH' then 1 when 'MEDIUM' then 2 else 3 end
                """;
        return jdbc.query(sql, owner(ownerId), (rs, row) ->
                new StatsResponse.PriorityStat(rs.getString("priority"), rs.getLong("total"), rs.getLong("open_tasks")));
    }

    public List<StatsResponse.AiStat> aiSuggestions(long ownerId) {
        String sql = """
                select source,
                       count(*) as total,
                       coalesce(sum(case when accepted = true then 1 else 0 end), 0)  as accepted,
                       coalesce(sum(case when accepted = false then 1 else 0 end), 0) as rejected,
                       coalesce(avg(latency_ms), 0) as avg_latency
                from atm.ai_suggestions
                where owner_id = :ownerId
                group by source
                order by source
                """;
        return jdbc.query(sql, owner(ownerId), (rs, row) -> {
            long accepted = rs.getLong("accepted");
            long rejected = rs.getLong("rejected");
            Double rate = accepted + rejected == 0 ? null
                    : Math.round(1000.0 * accepted / (accepted + rejected)) / 10.0;
            return new StatsResponse.AiStat(rs.getString("source"), rs.getLong("total"), accepted, rejected, rate,
                    Math.round(rs.getDouble("avg_latency")));
        });
    }

    private static MapSqlParameterSource owner(long ownerId) {
        return new MapSqlParameterSource("ownerId", ownerId);
    }
}

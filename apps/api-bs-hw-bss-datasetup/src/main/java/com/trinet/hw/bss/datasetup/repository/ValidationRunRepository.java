package com.trinet.hw.bss.datasetup.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trinet.hw.bss.datasetup.dto.RunDetail;
import com.trinet.hw.bss.datasetup.dto.RunSummary;
import com.trinet.hw.bss.datasetup.model.CheckResult;
import com.trinet.hw.bss.datasetup.model.CheckResult.Result;
import com.trinet.hw.bss.datasetup.model.CheckResult.Severity;
import com.trinet.hw.bss.datasetup.model.Evaluated;
import com.trinet.hw.bss.datasetup.model.Report;
import com.trinet.hw.bss.datasetup.model.Rule.Trigger;
import com.trinet.hw.bss.datasetup.model.Stage;
import com.trinet.hw.bss.datasetup.security.Actor;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** validation_run / validation_result: every stored run with the rule versions it used. */
@Repository
@RequiredArgsConstructor
public class ValidationRunRepository {

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final Clock clock;

    /** Inserts the run header; returns its id. */
    public long insertRun(Long setupId, Trigger trigger, Stage stage, String area, LocalDateTime started, String outcome,
                          int blocking, int warnings, int passed) {
        var keys = new GeneratedKeyHolder();
        jdbc.update("""
                INSERT INTO validation_run (setup_request_id, trigger_type, stage, area, started_by, started_at, finished_at, outcome,
                    blocking_failures, warnings, passed)
                VALUES (:setup, :trigger, :stage, :area, :by, :started, :finished, :outcome, :blocking, :warnings, :passed)""",
                new MapSqlParameterSource()
                        .addValue("setup", setupId).addValue("trigger", trigger.name()).addValue("stage", stage.name())
                        .addValue("area", area).addValue("by", Actor.current().id())
                        .addValue("started", started).addValue("finished", LocalDateTime.now(clock)).addValue("outcome", outcome)
                        .addValue("blocking", blocking).addValue("warnings", warnings).addValue("passed", passed),
                keys, new String[] {"id"});
        return Objects.requireNonNull(keys.getKey()).longValue();
    }

    /** One validation_result row per evaluated rule, in one batch. */
    public void insertResults(long runId, List<Evaluated> results) {
        var batch = results.stream().map(e -> {
            var c = e.check();
            return (SqlParameterSource) new MapSqlParameterSource()
                    .addValue("run", runId).addValue("rule", c.checkId()).addValue("version", e.rule().version())
                    .addValue("severity", c.severity().name()).addValue("result", c.result().name())
                    .addValue("count", c.rowCount()).addValue("rows", c.rows().isEmpty() ? null : json(c.rows()))
                    .addValue("expected", c.expected() == null ? null : truncate(json(c.expected()), 1000))
                    .addValue("actual", c.actual() == null ? null : truncate(json(c.actual()), 1000))
                    .addValue("message", e.message() == null ? null : truncate(e.message(), 1000)).addValue("ms", e.durationMs());
        }).toArray(SqlParameterSource[]::new);
        jdbc.batchUpdate("""
                INSERT INTO validation_result (run_id, rule_id, rule_version, severity, result, row_count, sample_rows, expected, actual,
                    message, duration_ms)
                VALUES (:run, :rule, :version, :severity, :result, :count, :rows, :expected, :actual, :message, :ms)""", batch);
    }

    public List<RunSummary> forSetup(Long setupId, int limit) {
        return jdbc.query("SELECT * FROM validation_run WHERE setup_request_id = :id ORDER BY started_at DESC, id DESC LIMIT :limit",
                new MapSqlParameterSource("id", setupId).addValue("limit", limit), (rs, i) -> summary(rs));
    }

    /** The setup's most recent stored run of this trigger. */
    public Optional<Long> latestRunId(Long setupId, Trigger trigger) {
        return jdbc.queryForList("""
                SELECT id FROM validation_run
                WHERE setup_request_id = :id AND trigger_type = :trigger
                ORDER BY started_at DESC, id DESC
                LIMIT 1""", new MapSqlParameterSource("id", setupId).addValue("trigger", trigger.name()), Long.class).stream().findFirst();
    }

    public Optional<RunDetail> detail(Long runId) {
        var run = jdbc.query("SELECT * FROM validation_run WHERE id = :id", new MapSqlParameterSource("id", runId), (rs, i) -> summary(rs))
                .stream().findFirst();
        return run.map(r -> {
            var titles = jdbc.query("SELECT rule_id, version, title, fix_hint FROM validation_rule", new MapSqlParameterSource(),
                    (rs, i) -> Map.entry(rs.getString(1) + "@" + rs.getInt(2), new String[] {rs.getString(3), rs.getString(4)}));
            var byKey = titles.stream().collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a));
            var checks = jdbc.query("SELECT * FROM validation_result WHERE run_id = :id ORDER BY id", new MapSqlParameterSource("id", runId),
                    (rs, i) -> {
                        var t = byKey.getOrDefault(rs.getString("rule_id") + "@" + rs.getInt("rule_version"), new String[] {rs.getString("rule_id"), null});
                        var result = Result.valueOf(rs.getString("result"));
                        var message = rs.getString("message");
                        return new CheckResult(rs.getString("rule_id"), Severity.valueOf(rs.getString("severity")), result, t[0],
                                message != null ? message : t[1], value(rs.getString("expected")), value(rs.getString("actual")),
                                rs.getInt("row_count"), rows(rs.getString("sample_rows")));
                    });
            return new RunDetail(r, new Report(r.stage().name(), r.startedAt(), checks, r.id()));
        });
    }

    private static RunSummary summary(ResultSet rs) throws SQLException {
        return new RunSummary(rs.getLong("id"), rs.getObject("setup_request_id", Long.class), Trigger.valueOf(rs.getString("trigger_type")),
                Stage.valueOf(rs.getString("stage")), rs.getString("area"), rs.getString("started_by"),
                rs.getObject("started_at", LocalDateTime.class), rs.getString("outcome"), rs.getInt("blocking_failures"),
                rs.getInt("warnings"), rs.getInt("passed"));
    }

    private String json(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<Map<String, Object>> rows(String json) {
        if (json == null) return List.of();
        try {
            return mapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Expected and actual are stored as JSON, so a number stays a number. */
    private Object value(String json) {
        if (json == null) return null;
        try {
            return mapper.readValue(json, Object.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String truncate(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }
}

package com.trinet.hw.bss.datasetup.repository;

import com.trinet.hw.bss.datasetup.model.CheckResult.Severity;
import com.trinet.hw.bss.datasetup.model.Rule;
import com.trinet.hw.bss.datasetup.model.Stage;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** validation_rule: every version of every rule. */
@Repository
@RequiredArgsConstructor
public class RuleRepository {

    private final NamedParameterJdbcTemplate jdbc;

    /** The live rules: the highest APPROVED version of every rule that is not retired. */
    public List<Rule> live() {
        return jdbc.query("""
                SELECT r.* FROM validation_rule r
                WHERE r.status = 'APPROVED' AND r.version = (
                    SELECT MAX(x.version) FROM validation_rule x WHERE x.rule_id = r.rule_id AND x.status = 'APPROVED')
                ORDER BY r.rule_id""", new MapSqlParameterSource(), (rs, i) -> map(rs));
    }

    /** The newest version of every rule (draft, approved or retired). */
    public List<Rule> latest() {
        return jdbc.query("""
                SELECT r.* FROM validation_rule r
                WHERE r.version = (SELECT MAX(x.version) FROM validation_rule x WHERE x.rule_id = r.rule_id)
                ORDER BY r.rule_id""", new MapSqlParameterSource(), (rs, i) -> map(rs));
    }

    public List<Rule> versions(String ruleId) {
        return jdbc.query("SELECT * FROM validation_rule WHERE rule_id = :id ORDER BY version DESC",
                new MapSqlParameterSource("id", ruleId), (rs, i) -> map(rs));
    }

    public boolean exists(String ruleId) {
        var n = jdbc.queryForObject("SELECT COUNT(*) FROM validation_rule WHERE rule_id = :id", new MapSqlParameterSource("id", ruleId), Long.class);
        return n != null && n > 0;
    }

    public void insert(Rule r) {
        jdbc.update("""
                INSERT INTO validation_rule (rule_id, version, area, title, fix_hint, severity, stages, kind, sql_text, owner, status,
                    created_by, created_at, approved_by, approved_at)
                VALUES (:ruleId, :version, :area, :title, :fix, :severity, :stages, :kind, :sql, :owner, :status, :createdBy, :createdAt,
                    :approvedBy, :approvedAt)""",
                new MapSqlParameterSource()
                        .addValue("ruleId", r.ruleId()).addValue("version", r.version()).addValue("area", r.area())
                        .addValue("title", r.title()).addValue("fix", r.fix()).addValue("severity", r.severity().name())
                        .addValue("stages", r.stages().stream().map(Enum::name).sorted().collect(Collectors.joining(",")))
                        .addValue("kind", r.kind().name()).addValue("sql", r.sql()).addValue("owner", r.owner())
                        .addValue("status", r.status().name()).addValue("createdBy", r.createdBy()).addValue("createdAt", r.createdAt())
                        .addValue("approvedBy", r.approvedBy()).addValue("approvedAt", r.approvedAt()));
    }

    public void approve(Long pk, String by, LocalDateTime at) {
        jdbc.update("UPDATE validation_rule SET status = 'APPROVED', approved_by = :by, approved_at = :at WHERE id = :pk",
                new MapSqlParameterSource("pk", pk).addValue("by", by).addValue("at", at));
    }

    /** Retiring takes every version out of use, so an older approved version cannot come back to life. */
    public void retire(String ruleId) {
        jdbc.update("UPDATE validation_rule SET status = 'RETIRED' WHERE rule_id = :id", new MapSqlParameterSource("id", ruleId));
    }

    private static Rule map(ResultSet rs) throws SQLException {
        var stages = EnumSet.noneOf(Stage.class);
        Arrays.stream(rs.getString("stages").split(",")).map(String::trim).filter(s -> !s.isEmpty()).map(Stage::valueOf).forEach(stages::add);
        return new Rule(rs.getLong("id"), rs.getString("rule_id"), rs.getInt("version"), rs.getString("area"), rs.getString("title"),
                rs.getString("fix_hint"), Severity.valueOf(rs.getString("severity")), stages, Rule.Kind.valueOf(rs.getString("kind")),
                rs.getString("sql_text"), rs.getString("owner"), Rule.Status.valueOf(rs.getString("status")),
                rs.getString("created_by"), rs.getObject("created_at", LocalDateTime.class),
                rs.getString("approved_by"), rs.getObject("approved_at", LocalDateTime.class));
    }
}

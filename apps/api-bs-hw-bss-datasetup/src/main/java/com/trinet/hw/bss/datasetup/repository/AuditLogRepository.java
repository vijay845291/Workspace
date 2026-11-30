package com.trinet.hw.bss.datasetup.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trinet.hw.bss.datasetup.dto.AuditEntry;
import com.trinet.hw.bss.datasetup.dto.AuditFilter;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

/** audit_log: insert-only, old and new values stored as JSON text. */
@Repository
@RequiredArgsConstructor
public class AuditLogRepository {

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper mapper;

    private static final String INSERT = """
            INSERT INTO audit_log (setup_request_id, entity_table, entity_key, action, old_value, new_value, actor, actor_role, acted_at)
            VALUES (:setup, :table, :key, :action, :old, :new, :actor, :role, :at)""";

    /** One entry of a batch: the record key and its old and new values as JSON. */
    public record Row(String key, String oldJson, String newJson) {}

    public void insert(Long setupRequestId, String table, String key, AuditAction action, String oldJson, String newJson,
                       String actor, String actorRole, LocalDateTime actedAt) {
        jdbc.update(INSERT, params(setupRequestId, table, action, new Row(key, oldJson, newJson), actor, actorRole, actedAt));
    }

    public void insertAll(Long setupRequestId, String table, AuditAction action, List<Row> rows, String actor, String actorRole,
                          LocalDateTime actedAt) {
        jdbc.batchUpdate(INSERT, rows.stream().map(r -> params(setupRequestId, table, action, r, actor, actorRole, actedAt))
                .toArray(SqlParameterSource[]::new));
    }

    private static MapSqlParameterSource params(Long setupRequestId, String table, AuditAction action, Row row, String actor,
                                                String actorRole, LocalDateTime actedAt) {
        return new MapSqlParameterSource("setup", setupRequestId).addValue("table", table).addValue("key", row.key())
                .addValue("action", action.name()).addValue("old", row.oldJson()).addValue("new", row.newJson())
                .addValue("actor", actor).addValue("role", actorRole).addValue("at", actedAt);
    }

    public Page<AuditEntry> search(AuditFilter f, Pageable pageable) {
        var where = new StringBuilder(" WHERE 1 = 1");
        var p = new MapSqlParameterSource();
        if (f.setupId() != null) { where.append(" AND setup_request_id = :setup"); p.addValue("setup", f.setupId()); }
        if (f.table() != null) { where.append(" AND entity_table = :table"); p.addValue("table", f.table()); }
        if (f.key() != null) { where.append(" AND entity_key = :key"); p.addValue("key", f.key()); }
        if (f.actor() != null) { where.append(" AND actor = :actor"); p.addValue("actor", f.actor()); }
        if (f.action() != null) { where.append(" AND action = :action"); p.addValue("action", f.action().name()); }
        if (f.from() != null) { where.append(" AND acted_at >= :from"); p.addValue("from", f.from()); }
        if (f.to() != null) { where.append(" AND acted_at < :to"); p.addValue("to", f.to()); }
        var total = jdbc.queryForObject("SELECT COUNT(*) FROM audit_log" + where, p, Long.class);
        p.addValue("limit", pageable.getPageSize()).addValue("offset", pageable.getOffset());
        var rows = jdbc.query("SELECT * FROM audit_log" + where + " ORDER BY acted_at DESC, id DESC LIMIT :limit OFFSET :offset", p,
                (rs, i) -> entry(rs));
        return new PageImpl<>(rows, pageable, total == null ? 0 : total);
    }

    /** Data changes a setup made to the given tables, oldest first. */
    public List<AuditEntry> changesOf(Long setupRequestId, Collection<String> tables) {
        return jdbc.query("""
                        SELECT * FROM audit_log
                        WHERE setup_request_id = :id AND entity_table IN (:tables) AND action IN ('CREATE', 'UPDATE', 'DELETE', 'UPLOAD')
                        ORDER BY acted_at, id""",
                new MapSqlParameterSource("id", setupRequestId).addValue("tables", tables), (rs, i) -> entry(rs));
    }

    /** Phase and status changes of a setup, oldest first. */
    public List<AuditEntry> phaseHistory(Long setupRequestId) {
        return jdbc.query("SELECT * FROM audit_log WHERE setup_request_id = :id AND action IN ('PHASE', 'STATUS') ORDER BY acted_at, id",
                new MapSqlParameterSource("id", setupRequestId), (rs, i) -> entry(rs));
    }

    private AuditEntry entry(ResultSet rs) throws SQLException {
        return new AuditEntry(rs.getLong("id"), rs.getObject("setup_request_id", Long.class), rs.getString("entity_table"),
                rs.getString("entity_key"), AuditAction.valueOf(rs.getString("action")), node(rs.getString("old_value")),
                node(rs.getString("new_value")), rs.getString("actor"), rs.getString("actor_role"),
                rs.getObject("acted_at", LocalDateTime.class));
    }

    /** Stored JSON as a tree; text that is not JSON is kept as a text node. */
    private JsonNode node(String json) {
        if (json == null) return null;
        try {
            return mapper.readTree(json);
        } catch (JsonProcessingException e) {
            return mapper.getNodeFactory().textNode(json);
        }
    }
}

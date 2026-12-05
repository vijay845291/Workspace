package com.trinet.hw.bss.datasetup.repository;

import com.trinet.hw.bss.datasetup.model.BplPull;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** bpl_snapshot: the BPL response of every load and re-pull, insert-only (D-39). */
@Repository
@RequiredArgsConstructor
public class BplSnapshotRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public void insert(Long setupRequestId, LocalDateTime pulledAt, String sha256, String payload) {
        jdbc.update("""
                INSERT INTO bpl_snapshot (setup_request_id, pulled_at, payload_sha256, payload)
                VALUES (:setup, :pulledAt, :sha, :payload)""",
                new MapSqlParameterSource()
                        .addValue("setup", setupRequestId).addValue("pulledAt", pulledAt)
                        .addValue("sha", sha256).addValue("payload", payload));
    }

    /** The payload of the setup's most recent pull. */
    public Optional<String> latestPayload(Long setupRequestId) {
        return jdbc.queryForList("""
                SELECT payload FROM bpl_snapshot
                WHERE setup_request_id = :setup
                ORDER BY pulled_at DESC, id DESC
                LIMIT 1""", new MapSqlParameterSource("setup", setupRequestId), String.class).stream().findFirst();
    }

    /** Time and hash of the setup's most recent pull, without reading the payload. */
    public Optional<BplPull> latestPull(Long setupRequestId) {
        return jdbc.query("""
                SELECT pulled_at, payload_sha256 FROM bpl_snapshot
                WHERE setup_request_id = :setup
                ORDER BY pulled_at DESC, id DESC
                LIMIT 1""", new MapSqlParameterSource("setup", setupRequestId),
                (rs, i) -> new BplPull(rs.getObject("pulled_at", LocalDateTime.class), rs.getString("payload_sha256"))).stream().findFirst();
    }

    /** Time of the most recent pull of each given setup, in one query; setups never loaded are absent. */
    public Map<Long, LocalDateTime> latestPulledAt(Collection<Long> setupRequestIds) {
        var result = new HashMap<Long, LocalDateTime>();
        if (setupRequestIds.isEmpty()) return result;
        jdbc.query("""
                SELECT setup_request_id, MAX(pulled_at) AS pulled_at FROM bpl_snapshot
                WHERE setup_request_id IN (:ids)
                GROUP BY setup_request_id""", new MapSqlParameterSource("ids", setupRequestIds),
                rs -> {
                    result.put(rs.getLong("setup_request_id"), rs.getObject("pulled_at", LocalDateTime.class));
                });
        return result;
    }
}

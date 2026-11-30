package com.trinet.hw.bss.datasetup.repository;

import com.trinet.hw.bss.datasetup.model.BenefitType;
import com.trinet.hw.bss.datasetup.security.Actor;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** benefit_type: BSS plan types and the BPL-type → BSS-type mapping (BR-08). */
@Repository
@RequiredArgsConstructor
public class BenefitTypeRepository {

    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;

    public List<BenefitType> findAll() {
        return jdbc.query("SELECT benefit_type_code, name, display_sequence, mapped_benefit_type_code FROM benefit_type ORDER BY benefit_type_code",
                Map.of(), (rs, i) -> new BenefitType(rs.getString(1), rs.getString(2), rs.getObject(3, Integer.class), rs.getString(4)));
    }

    public Set<String> codes() {
        return new HashSet<>(jdbc.queryForList("SELECT benefit_type_code FROM benefit_type", Map.of(), String.class));
    }

    /** Every type with the BSS type it resolves to: its mapped type, else itself. */
    public Map<String, String> resolution() {
        return jdbc.query("SELECT benefit_type_code, COALESCE(mapped_benefit_type_code, benefit_type_code) FROM benefit_type", rs -> {
            var map = new HashMap<String, String>();
            while (rs.next()) map.put(rs.getString(1), rs.getString(2));
            return map;
        });
    }

    public boolean exists(String code) {
        var n = jdbc.queryForObject("SELECT COUNT(*) FROM benefit_type WHERE benefit_type_code = :c", Map.of("c", code), Long.class);
        return n != null && n > 0;
    }

    /** The BSS type {@code code} is mapped to, if any. */
    public Optional<String> mappedOf(String code) {
        return jdbc.queryForList("SELECT mapped_benefit_type_code FROM benefit_type WHERE benefit_type_code = :c", Map.of("c", code), String.class)
                .stream().filter(Objects::nonNull).findFirst();
    }

    public boolean isMappingTarget(String code) {
        var n = jdbc.queryForObject("SELECT COUNT(*) FROM benefit_type WHERE mapped_benefit_type_code = :c", Map.of("c", code), Long.class);
        return n != null && n > 0;
    }

    public void insert(String code, String name, Integer displaySequence) {
        jdbc.update("""
                INSERT INTO benefit_type (benefit_type_code, name, display_sequence, created_by, created_at)
                VALUES (:code, :name, :seq, :by, :at)""",
                audited().addValue("code", code).addValue("name", name).addValue("seq", displaySequence));
    }

    public void setMapping(String code, String target) {
        jdbc.update("UPDATE benefit_type SET mapped_benefit_type_code = :t, updated_by = :by, updated_at = :at WHERE benefit_type_code = :c",
                audited().addValue("t", target).addValue("c", code));
    }

    private MapSqlParameterSource audited() {
        return new MapSqlParameterSource().addValue("by", Actor.current().id()).addValue("at", LocalDateTime.now(clock));
    }
}

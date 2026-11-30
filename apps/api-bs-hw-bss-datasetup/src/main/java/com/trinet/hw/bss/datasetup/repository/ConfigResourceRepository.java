package com.trinet.hw.bss.datasetup.repository;

import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.helper.ResourceDef;
import com.trinet.hw.bss.datasetup.helper.ResourceDef.Child;
import com.trinet.hw.bss.datasetup.helper.ResourceDef.Ref;
import com.trinet.hw.bss.datasetup.security.Actor;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/**
 * Row access for the Phase 04 configuration tables described by {@link ResourceDef}. Table and column names come only
 * from the code-defined catalog (ConfigResources); every value is a bound parameter.
 */
@Repository
@RequiredArgsConstructor
public class ConfigResourceRepository {

    private static final String RULE_SETS_OF_COHORT = "offering_rule_set_id IN (SELECT id FROM offering_rule_set WHERE cohort_id = :cohort)";
    private static final String COHORT_BUNDLES = "SELECT %s FROM cohort_bundle WHERE cohort_id = :cohort";
    private static final String BUNDLES_OF_COHORT = "bundle_id IN (" + COHORT_BUNDLES.formatted("bundle_id") + ")";

    /**
     * Per table, the rows that belong to one cohort (parameter {@code :cohort}), on any date: directly, through its rule
     * sets, or through the bundles linked to it. Disability options have no link to a cohort in the data model, so every
     * option is shown.
     */
    private static final Map<String, String> COHORT_SCOPE = Map.ofEntries(
            Map.entry("cohort", "id = :cohort"),
            Map.entry("cohort_plan_year", "cohort_id = :cohort"),
            Map.entry("offering_rule_set", "cohort_id = :cohort"),
            Map.entry("offering_rule_flag", RULE_SETS_OF_COHORT),
            Map.entry("offering_rule_config", RULE_SETS_OF_COHORT),
            Map.entry("carrier_rule", RULE_SETS_OF_COHORT),
            Map.entry("benefit_supplement_excess_option", RULE_SETS_OF_COHORT),
            Map.entry("benefit_supplement_voluntary_plan_type", RULE_SETS_OF_COHORT),
            Map.entry("carrier_rule_primary", "carrier_rule_id IN (SELECT r.id FROM carrier_rule r JOIN offering_rule_set s "
                    + "ON s.id = r.offering_rule_set_id WHERE s.cohort_id = :cohort)"),
            Map.entry("cohort_bundle", "cohort_id = :cohort"),
            Map.entry("bundle", "id IN (" + COHORT_BUNDLES.formatted("bundle_id") + ")"),
            Map.entry("bundle_plan", BUNDLES_OF_COHORT),
            Map.entry("bundle_disability_option", BUNDLES_OF_COHORT),
            Map.entry("bundle_life_disability_default_plan", BUNDLES_OF_COHORT),
            Map.entry("naics_default_bundle", "cohort_bundle_id IN (" + COHORT_BUNDLES.formatted("id") + ")"),
            Map.entry("disability_option", "1 = 1"),
            Map.entry("disability_option_plan", "1 = 1"));

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final Clock clock;

    /** Rows in effect on {@code on} (dated tables), by id. */
    public List<Map<String, Object>> list(ResourceDef def, LocalDate on) {
        var sql = "SELECT * FROM " + def.table() + (def.dated() ? " WHERE effective_date <= :on AND end_date >= :on" : "") + " ORDER BY id";
        return namedJdbc.queryForList(sql, new MapSqlParameterSource("on", on)).stream().map(ConfigResourceRepository::normalize).toList();
    }

    /**
     * Rows of one cohort (see {@link #COHORT_SCOPE}), by id. With {@code on}, only rows in effect that day (dated tables
     * by their effective dates, cohort plan years by their start and end dates); without it, rows of every date.
     */
    public List<Map<String, Object>> listForCohort(ResourceDef def, Long cohortId, LocalDate on) {
        var conditions = new ArrayList<String>();
        conditions.add(COHORT_SCOPE.get(def.table()));
        if (on != null && def.dated()) conditions.add("effective_date <= :on AND end_date >= :on");
        if (on != null && def.table().equals("cohort_plan_year")) conditions.add("start_date <= :on AND end_date >= :on");
        var sql = "SELECT * FROM " + def.table() + " WHERE " + String.join(" AND ", conditions) + " ORDER BY id";
        return namedJdbc.queryForList(sql, new MapSqlParameterSource("cohort", cohortId).addValue("on", on)).stream()
                .map(ConfigResourceRepository::normalize).toList();
    }

    public Optional<Map<String, Object>> find(ResourceDef def, Long id) {
        return jdbc.queryForList("SELECT * FROM " + def.table() + " WHERE id = ?", id).stream().findFirst().map(ConfigResourceRepository::normalize);
    }

    public long insert(ResourceDef def, Map<String, Object> values) {
        var cols = new ArrayList<>(values.keySet());
        cols.add("created_by");
        cols.add("created_at");
        var args = new ArrayList<>(values.values());
        args.add(Actor.current().id());
        args.add(LocalDateTime.now(clock));
        var sql = "INSERT INTO " + def.table() + " (" + String.join(", ", cols) + ") VALUES (" + "?, ".repeat(cols.size() - 1) + "?)";
        var keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.size(); i++) ps.setObject(i + 1, args.get(i));
            return ps;
        }, keys);
        var generated = keys.getKeys();
        return ((Number) generated.get(generated.containsKey("id") ? "id" : generated.keySet().iterator().next())).longValue();
    }

    public void update(ResourceDef def, Long id, Map<String, Object> changes) {
        if (changes.isEmpty()) return;
        var sets = new ArrayList<String>();
        var args = new ArrayList<Object>();
        changes.forEach((k, v) -> {
            sets.add(k + " = ?");
            args.add(v);
        });
        sets.add("updated_by = ?");
        args.add(Actor.current().id());
        sets.add("updated_at = ?");
        args.add(LocalDateTime.now(clock));
        args.add(id);
        jdbc.update("UPDATE " + def.table() + " SET " + String.join(", ", sets) + " WHERE id = ?", args.toArray());
    }

    public void end(ResourceDef def, Long id, LocalDate endDate) {
        jdbc.update("UPDATE " + def.table() + " SET end_date = ?, updated_by = ?, updated_at = ? WHERE id = ?",
                endDate, Actor.current().id(), LocalDateTime.now(clock), id);
    }

    /** Deletes one row; a DataIntegrityViolationException means other rows still point to it. */
    public void delete(ResourceDef def, Long id) {
        jdbc.update("DELETE FROM " + def.table() + " WHERE id = ?", id);
    }

    /** Ids of the child rows pointing to {@code parentId}; with {@code inEffectFrom}, only those not ended before it. */
    public List<Long> childIds(Child child, Long parentId, LocalDate inEffectFrom) {
        return inEffectFrom == null
                ? jdbc.queryForList("SELECT id FROM " + child.table() + " WHERE " + child.fkColumn() + " = ?", Long.class, parentId)
                : jdbc.queryForList("SELECT id FROM " + child.table() + " WHERE " + child.fkColumn() + " = ? AND end_date >= ?",
                        Long.class, parentId, inEffectFrom);
    }

    /** True when the referenced row exists (and, for a dated table, is in effect on {@code on}). */
    public boolean referenceExists(Ref ref, Object value, boolean dated, LocalDate on) {
        var sql = "SELECT COUNT(*) FROM " + ref.table() + " WHERE " + ref.key() + " = ?" + (dated ? " AND effective_date <= ? AND end_date >= ?" : "");
        var n = dated ? jdbc.queryForObject(sql, Long.class, value, on, on) : jdbc.queryForObject(sql, Long.class, value);
        return n != null && n > 0;
    }

    /** Context for the catalog's cross-row validators. */
    public ResourceDef.Ctx validationContext(SetupRequest setup) {
        return new ResourceDef.Ctx(setup, setup.getPlanYearStartDate(), jdbc);
    }

    /** JDBC returns java.sql types and upper-case keys on some drivers; the change rule works on java.time and lower case. */
    private static Map<String, Object> normalize(Map<String, Object> row) {
        var out = new LinkedHashMap<String, Object>();
        row.forEach((k, v) -> out.put(k.toLowerCase(),
                v instanceof java.sql.Date d ? d.toLocalDate() : v instanceof java.sql.Timestamp t ? t.toLocalDateTime() : v));
        return out;
    }
}

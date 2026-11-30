package com.trinet.hw.bss.datasetup.repository;

import static com.trinet.hw.bss.datasetup.util.EffectiveDates.OPEN_END;

import com.trinet.hw.bss.datasetup.client.BplPayload;
import com.trinet.hw.bss.datasetup.dto.BaseMapping;
import com.trinet.hw.bss.datasetup.dto.BasePlanUpdate;
import com.trinet.hw.bss.datasetup.dto.ExistingPlan;
import com.trinet.hw.bss.datasetup.dto.NameRow;
import com.trinet.hw.bss.datasetup.dto.PlanRegion;
import com.trinet.hw.bss.datasetup.dto.PlanRow;
import com.trinet.hw.bss.datasetup.security.Actor;
import com.trinet.hw.bss.datasetup.util.EffectiveDates;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

/** SQL for offering plans and their children (names, regions, base mapping). */
@Repository
@RequiredArgsConstructor
public class PlanRepository {

    private static final String PLAN_COLUMNS = """
            offering_benefit_plan_code, open_enrollment_quarter, name, benefit_type_code, offering_carrier_id, situs,
            plan_category_code, is_widely_available, is_bundle_exclusive, associated_offering_benefit_plan_code,
            effective_date, end_date, setup_request_id""";

    private static final String REGIONS = "offering_benefit_plan_regions";
    private static final String BASE_MAPPING = "offering_base_benefit_plan_mapping";

    private static final RowMapper<PlanRow> PLAN = (rs, i) -> new PlanRow(rs.getString(1), rs.getString(2), rs.getString(3),
            rs.getString(4), rs.getObject(5, Long.class), rs.getString(6), rs.getString(7), rs.getObject(8, Boolean.class),
            rs.getObject(9, Boolean.class), rs.getString(10), rs.getObject(11, LocalDate.class), rs.getObject(12, LocalDate.class),
            rs.getObject(13, Long.class));

    /** Active plans of a quarter on a date, joined to the plan name in effect then. Read only from the active-plan view (BR-06). */
    private static final String ACTIVE_PLANS_FROM = """
            FROM v_offering_benefit_plan_active p
            LEFT JOIN offering_benefit_plan_name n
              ON n.offering_benefit_plan_code = p.offering_benefit_plan_code AND n.open_enrollment_quarter = p.open_enrollment_quarter
             AND n.effective_date = (SELECT MAX(x.effective_date) FROM offering_benefit_plan_name x
                                     WHERE x.offering_benefit_plan_code = p.offering_benefit_plan_code
                                       AND x.open_enrollment_quarter = p.open_enrollment_quarter AND x.effective_date <= :on)
            WHERE p.open_enrollment_quarter = :q AND p.effective_date <= :on AND p.end_date >= :on""";

    private static final String SEARCH_BY_CODE_OR_NAME =
            " AND (UPPER(p.offering_benefit_plan_code) LIKE :pattern OR UPPER(COALESCE(n.name, p.name)) LIKE :pattern)";

    private static final String SORT_BY_CODE = "code";

    /** SQL of each sort property the plan list accepts (PlanQueryServiceImpl.SORTABLE). */
    private static final Map<String, String> ACTIVE_PLAN_SORT = Map.of(SORT_BY_CODE, "p.offering_benefit_plan_code", "name", "COALESCE(n.name, p.name)");

    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;

    // ---------- plans ----------

    public Map<String, ExistingPlan> plansInQuarter(String quarter) {
        return jdbc.query("""
                        SELECT p.offering_benefit_plan_code, p.name, p.end_date,
                               CASE WHEN a.offering_benefit_plan_code IS NULL THEN 0 ELSE 1 END,
                               p.benefit_type_code, p.situs, p.plan_category_code, p.offering_carrier_id
                        FROM offering_benefit_plan p
                        LEFT JOIN v_offering_benefit_plan_active a
                          ON a.offering_benefit_plan_code = p.offering_benefit_plan_code
                         AND a.open_enrollment_quarter = p.open_enrollment_quarter
                        WHERE p.open_enrollment_quarter = :q""",
                        Map.of("q", quarter),
                        (rs, i) -> new ExistingPlan(rs.getString(1), rs.getString(2), rs.getObject(3, LocalDate.class), rs.getInt(4) == 1,
                                rs.getString(5), rs.getString(6), rs.getString(7), rs.getObject(8, Long.class)))
                .stream().collect(Collectors.toMap(ExistingPlan::code, Function.identity()));
    }

    public List<PlanRow> plans(String quarter, Collection<String> codes) {
        if (codes.isEmpty()) return List.of();
        return jdbc.query("SELECT " + PLAN_COLUMNS + " FROM offering_benefit_plan WHERE open_enrollment_quarter = :q "
                + "AND offering_benefit_plan_code IN (:codes) ORDER BY offering_benefit_plan_code", Map.of("q", quarter, "codes", codes), PLAN);
    }

    public List<PlanRow> plansOfSetup(Long setupRequestId) {
        return jdbc.query("SELECT " + PLAN_COLUMNS + " FROM offering_benefit_plan WHERE setup_request_id = :id ORDER BY offering_benefit_plan_code",
                Map.of("id", setupRequestId), PLAN);
    }

    /** Active plans of a quarter on a date (consumers' view, FR-30). */
    public List<PlanRow> activePlans(String quarter, LocalDate on) {
        return jdbc.query("SELECT " + PLAN_COLUMNS + " FROM v_offering_benefit_plan_active WHERE open_enrollment_quarter = :q "
                + "AND effective_date <= :on AND end_date >= :on ORDER BY offering_benefit_plan_code", Map.of("q", quarter, "on", on), PLAN);
    }

    /** One page of a quarter's active plans on {@code on}, with the name in effect then; {@code search} matches code or name. */
    public List<PlanRow> activePlans(String quarter, LocalDate on, String search, Sort sort, int limit, long offset) {
        var params = activePlanParams(quarter, on, search).addValue("limit", limit).addValue("offset", offset);
        return jdbc.query("""
                SELECT p.offering_benefit_plan_code, p.open_enrollment_quarter, COALESCE(n.name, p.name), p.benefit_type_code,
                       p.offering_carrier_id, p.situs, p.plan_category_code, p.is_widely_available, p.is_bundle_exclusive,
                       p.associated_offering_benefit_plan_code, p.effective_date, p.end_date, p.setup_request_id
                """ + ACTIVE_PLANS_FROM + searchFilter(search) + orderBy(sort) + " LIMIT :limit OFFSET :offset", params, PLAN);
    }

    public long countActivePlans(String quarter, LocalDate on, String search) {
        var n = jdbc.queryForObject("SELECT COUNT(*) " + ACTIVE_PLANS_FROM + searchFilter(search), activePlanParams(quarter, on, search), Long.class);
        return n == null ? 0 : n;
    }

    private static MapSqlParameterSource activePlanParams(String quarter, LocalDate on, String search) {
        var params = new MapSqlParameterSource("q", quarter).addValue("on", on);
        if (hasText(search)) params.addValue("pattern", "%" + search.trim().toUpperCase(Locale.ROOT) + "%");
        return params;
    }

    /** A fixed SQL fragment; the search text itself is always a bound parameter. */
    private static String searchFilter(String search) {
        return hasText(search) ? SEARCH_BY_CODE_OR_NAME : "";
    }

    /** Sort fragments come only from {@link #ACTIVE_PLAN_SORT}; plan code breaks ties. */
    private static String orderBy(Sort sort) {
        var terms = new ArrayList<String>();
        sort.forEach(o -> terms.add(ACTIVE_PLAN_SORT.get(o.getProperty()) + (o.isAscending() ? " ASC" : " DESC")));
        terms.add(ACTIVE_PLAN_SORT.get(SORT_BY_CODE));
        return " ORDER BY " + String.join(", ", terms);
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    /**
     * Carrier of the same plan in another quarter: each quarter has its own plan codes, so the same plan is the one with
     * the same benefit type and name (questions.md Q-03, Q-04). The most recent one wins.
     */
    public Optional<Long> carrierOfSamePlanInOtherQuarter(String benefitTypeCode, String name, List<String> quarters) {
        return jdbc.queryForList("""
                        SELECT offering_carrier_id FROM offering_benefit_plan
                        WHERE benefit_type_code = :type AND UPPER(TRIM(name)) = UPPER(TRIM(:name))
                          AND open_enrollment_quarter IN (:quarters) AND offering_carrier_id IS NOT NULL
                        ORDER BY effective_date DESC""",
                new MapSqlParameterSource("type", benefitTypeCode).addValue("name", name).addValue("quarters", quarters), Long.class)
                .stream().findFirst();
    }

    public void insertPlan(BplPayload.Plan p, String quarter, LocalDate start, Long setupRequestId, String benefitTypeCode, Long carrierId) {
        jdbc.update("""
                INSERT INTO offering_benefit_plan (offering_benefit_plan_code, open_enrollment_quarter, effective_date, end_date, name,
                    benefit_type_code, offering_carrier_id, situs, plan_category_code, is_widely_available, is_bundle_exclusive,
                    setup_request_id, created_by, created_at)
                VALUES (:code, :q, :start, :end, :name, :bt, :carrier, :situs, :cat, :wide, :excl, :req, :by, :at)""",
                audit().addValue("code", p.planId()).addValue("q", quarter).addValue("start", start).addValue("end", OPEN_END)
                        .addValue("name", p.planName()).addValue("bt", benefitTypeCode).addValue("carrier", carrierId)
                        .addValue("situs", p.situs()).addValue("cat", p.planCategoryCode())
                        .addValue("wide", p.widelyAvailable()).addValue("excl", p.bundleExclusive()).addValue("req", setupRequestId));
    }

    public void setPlanCarrier(String code, String quarter, Long carrierId) {
        jdbc.update("""
                UPDATE offering_benefit_plan SET offering_carrier_id = :carrier, updated_by = :by, updated_at = :at
                WHERE offering_benefit_plan_code = :code AND open_enrollment_quarter = :q""",
                audit().addValue("carrier", carrierId).addValue("code", code).addValue("q", quarter));
    }

    public void updatePlanAttributes(String code, String quarter, String name, String category, Boolean widelyAvailable,
                                     Boolean bundleExclusive, String associatedPlanCode) {
        jdbc.update("""
                UPDATE offering_benefit_plan SET name = :name, plan_category_code = :cat, is_widely_available = :wide,
                    is_bundle_exclusive = :excl, associated_offering_benefit_plan_code = :assoc, updated_by = :by, updated_at = :at
                WHERE offering_benefit_plan_code = :code AND open_enrollment_quarter = :q""",
                audit().addValue("name", name).addValue("cat", category).addValue("wide", widelyAvailable).addValue("excl", bundleExclusive)
                        .addValue("assoc", associatedPlanCode).addValue("code", code).addValue("q", quarter));
    }

    public void setPlanName(String code, String quarter, String name) {
        jdbc.update("""
                UPDATE offering_benefit_plan SET name = :name, updated_by = :by, updated_at = :at
                WHERE offering_benefit_plan_code = :code AND open_enrollment_quarter = :q""",
                audit().addValue("name", name).addValue("code", code).addValue("q", quarter));
    }

    public void setAssociatedPlan(String code, String quarter, String associatedCode) {
        jdbc.update("""
                UPDATE offering_benefit_plan SET associated_offering_benefit_plan_code = :assoc
                WHERE offering_benefit_plan_code = :code AND open_enrollment_quarter = :q""",
                new MapSqlParameterSource().addValue("assoc", associatedCode).addValue("code", code).addValue("q", quarter));
    }

    public void setBenefitType(Long setupRequestId, Collection<String> codes, String benefitTypeCode) {
        jdbc.update("""
                UPDATE offering_benefit_plan SET benefit_type_code = :bt, updated_by = :by, updated_at = :at
                WHERE setup_request_id = :id AND offering_benefit_plan_code IN (:codes)""",
                audit().addValue("bt", benefitTypeCode).addValue("id", setupRequestId).addValue("codes", codes));
    }

    /** Ends an open-ended plan; returns the number of rows changed (0 when the plan is no longer open-ended). */
    public int endPlan(String code, String quarter, LocalDate endDate) {
        return jdbc.update("""
                UPDATE offering_benefit_plan SET end_date = :end, updated_by = :by, updated_at = :at
                WHERE offering_benefit_plan_code = :code AND open_enrollment_quarter = :q AND end_date = :open""",
                audit().addValue("end", endDate).addValue("code", code).addValue("q", quarter).addValue("open", OPEN_END));
    }

    /** Removes plans created by a setup with their children. A plan code belongs to one quarter, so its region and base-mapping rows go with it. */
    public void deleteSetupPlans(Long setupRequestId, String quarter, LocalDate start, Collection<String> codes) {
        var p = Map.of("id", setupRequestId, "q", quarter, "start", start, "codes", codes);
        jdbc.update("""
                UPDATE offering_benefit_plan SET associated_offering_benefit_plan_code = NULL
                WHERE open_enrollment_quarter = :q AND associated_offering_benefit_plan_code IN (:codes)""", p);
        jdbc.update("DELETE FROM offering_benefit_plan_name WHERE open_enrollment_quarter = :q AND offering_benefit_plan_code IN (:codes)", p);
        jdbc.update("DELETE FROM offering_benefit_plan_regions WHERE effective_date = :start AND offering_benefit_plan_code IN (:codes)", p);
        jdbc.update("DELETE FROM offering_base_benefit_plan_mapping WHERE effective_date = :start AND offering_benefit_plan_code IN (:codes)", p);
        jdbc.update("DELETE FROM offering_benefit_plan WHERE setup_request_id = :id AND offering_benefit_plan_code IN (:codes)", p);
    }

    // ---------- names (offering_benefit_plan_name) ----------

    public Optional<String> nameOn(String code, String quarter, LocalDate effective) {
        return jdbc.queryForList("""
                        SELECT name FROM offering_benefit_plan_name
                        WHERE offering_benefit_plan_code = :code AND open_enrollment_quarter = :q AND effective_date = :eff""",
                Map.of("code", code, "q", quarter, "eff", effective), String.class).stream().findFirst();
    }

    /** Returns the number of rows changed (0 when no name row starts on {@code effective}). */
    public int updateName(String code, String quarter, LocalDate effective, String name) {
        return jdbc.update("""
                UPDATE offering_benefit_plan_name SET name = :name, updated_by = :by, updated_at = :at
                WHERE offering_benefit_plan_code = :code AND open_enrollment_quarter = :q AND effective_date = :eff""",
                nameParams(code, quarter, effective, name));
    }

    public void insertName(String code, String quarter, LocalDate effective, String name) {
        jdbc.update("""
                INSERT INTO offering_benefit_plan_name (offering_benefit_plan_code, open_enrollment_quarter, effective_date, name, created_by, created_at)
                VALUES (:code, :q, :eff, :name, :by, :at)""", nameParams(code, quarter, effective, name));
    }

    public void deleteName(String code, String quarter, LocalDate effective) {
        jdbc.update("""
                DELETE FROM offering_benefit_plan_name
                WHERE offering_benefit_plan_code = :code AND open_enrollment_quarter = :q AND effective_date = :eff""",
                Map.of("code", code, "q", quarter, "eff", effective));
    }

    /** Every name row of the given plans of a quarter, oldest first, in one query; the end of a row is the day before the next starts. */
    public Map<String, List<NameRow>> nameHistory(String quarter, Collection<String> codes) {
        var starts = jdbc.query("""
                        SELECT offering_benefit_plan_code, name, effective_date FROM offering_benefit_plan_name
                        WHERE open_enrollment_quarter = :q AND offering_benefit_plan_code IN (:codes)
                        ORDER BY offering_benefit_plan_code, effective_date""",
                Map.of("q", quarter, "codes", codes),
                (rs, i) -> Map.entry(rs.getString(1), new NameRow(rs.getString(2), rs.getObject(3, LocalDate.class), OPEN_END)));
        var history = new HashMap<String, List<NameRow>>();
        for (var start : starts) {
            var rows = history.computeIfAbsent(start.getKey(), k -> new ArrayList<>());
            if (!rows.isEmpty()) {
                var previous = rows.get(rows.size() - 1);
                rows.set(rows.size() - 1, new NameRow(previous.name(), previous.effectiveDate(), EffectiveDates.endBefore(start.getValue().effectiveDate())));
            }
            rows.add(start.getValue());
        }
        return history;
    }

    private MapSqlParameterSource nameParams(String code, String quarter, LocalDate effective, String name) {
        return audit().addValue("code", code).addValue("q", quarter).addValue("eff", effective).addValue("name", name);
    }

    // ---------- regions (keyed by plan code, shared across quarters) ----------

    public List<PlanRegion> regions(String code, LocalDate effective) {
        return jdbc.query("""
                        SELECT region, sub_region, is_mandatory FROM offering_benefit_plan_regions
                        WHERE offering_benefit_plan_code = :code AND effective_date = :eff ORDER BY id""",
                Map.of("code", code, "eff", effective), (rs, i) -> new PlanRegion(rs.getString(1), rs.getString(2), rs.getBoolean(3)));
    }

    /** Regions in effect on {@code on} for each of {@code codes}, in one query; plans without regions are absent. */
    public Map<String, List<PlanRegion>> regionsInEffect(Collection<String> codes, LocalDate on) {
        if (codes.isEmpty()) return Map.of();
        return jdbc.query("""
                        SELECT offering_benefit_plan_code, region, sub_region, is_mandatory FROM offering_benefit_plan_regions
                        WHERE offering_benefit_plan_code IN (:codes) AND effective_date <= :on AND end_date >= :on
                        ORDER BY offering_benefit_plan_code, id""",
                        Map.of("codes", codes, "on", on),
                        (rs, i) -> Map.entry(rs.getString(1), new PlanRegion(rs.getString(2), rs.getString(3), rs.getBoolean(4))))
                .stream().collect(Collectors.groupingBy(Map.Entry::getKey, Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
    }

    public boolean regionsInEffect(String code, LocalDate on) {
        return inEffect(REGIONS, code, on);
    }

    public Optional<LocalDate> nextRegionsStart(String code, LocalDate after) {
        return nextStart(REGIONS, code, after);
    }

    public void insertRegions(String code, LocalDate start, LocalDate end, List<PlanRegion> regions) {
        var by = Actor.current().id();
        var at = LocalDateTime.now(clock);
        var batch = regions.stream().map(r -> (SqlParameterSource) new MapSqlParameterSource()
                        .addValue("code", code).addValue("region", r.region()).addValue("mandatory", r.mandatory())
                        .addValue("sub", r.subRegion()).addValue("start", start).addValue("end", end).addValue("by", by).addValue("at", at))
                .toArray(SqlParameterSource[]::new);
        jdbc.batchUpdate("""
                INSERT INTO offering_benefit_plan_regions (offering_benefit_plan_code, region, is_mandatory, sub_region, effective_date, end_date, created_by, created_at)
                VALUES (:code, :region, :mandatory, :sub, :start, :end, :by, :at)""", batch);
    }

    public void deleteRegions(String code, LocalDate start) {
        jdbc.update("DELETE FROM offering_benefit_plan_regions WHERE offering_benefit_plan_code = :code AND effective_date = :start",
                Map.of("code", code, "start", start));
    }

    // ---------- base plan mapping (keyed by plan code, shared across quarters) ----------

    public List<BaseMapping> baseMappings(Collection<String> planCodes, LocalDate effective) {
        return jdbc.query("""
                        SELECT base_benefit_plan_code, offering_carrier_id, offering_benefit_plan_code, base_plan_description,
                               offering_plan_description, effective_date
                        FROM offering_base_benefit_plan_mapping
                        WHERE offering_benefit_plan_code IN (:codes) AND effective_date <= :eff AND end_date >= :eff
                        ORDER BY offering_benefit_plan_code""",
                Map.of("codes", planCodes, "eff", effective),
                (rs, i) -> new BaseMapping(rs.getString(1), rs.getObject(2, Long.class), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getObject(6, LocalDate.class)));
    }

    /** One description per base plan code among the mapping rows in effect on {@code on}. */
    public Map<String, String> basePlanDescriptions(Collection<String> baseCodes, LocalDate on) {
        var out = new HashMap<String, String>();
        jdbc.query("""
                        SELECT base_benefit_plan_code, MIN(base_plan_description)
                        FROM offering_base_benefit_plan_mapping
                        WHERE base_benefit_plan_code IN (:codes) AND effective_date <= :on AND end_date >= :on
                        GROUP BY base_benefit_plan_code""",
                Map.of("codes", baseCodes, "on", on), rs -> {
                    out.put(rs.getString(1), rs.getString(2));
                });
        return out;
    }

    public boolean baseMappingInEffect(String code, LocalDate on) {
        return inEffect(BASE_MAPPING, code, on);
    }

    public Optional<LocalDate> nextBaseMappingStart(String code, LocalDate after) {
        return nextStart(BASE_MAPPING, code, after);
    }

    public void insertBaseMapping(String basePlanCode, Long carrierId, String planCode, String baseDescription, String planDescription,
                                  LocalDate start, LocalDate end) {
        jdbc.update("""
                INSERT INTO offering_base_benefit_plan_mapping (base_benefit_plan_code, offering_carrier_id, offering_benefit_plan_code,
                    base_plan_description, offering_plan_description, effective_date, end_date, created_by, created_at)
                VALUES (:base, :carrier, :code, :baseDesc, :name, :start, :end, :by, :at)""",
                audit().addValue("base", basePlanCode).addValue("carrier", carrierId).addValue("code", planCode)
                        .addValue("baseDesc", baseDescription).addValue("name", planDescription).addValue("start", start).addValue("end", end));
    }

    public void setBaseMappingCarrier(String code, LocalDate start, Long carrierId) {
        jdbc.update("""
                UPDATE offering_base_benefit_plan_mapping SET offering_carrier_id = :carrier, updated_by = :by, updated_at = :at
                WHERE offering_benefit_plan_code = :code AND effective_date = :start""",
                audit().addValue("carrier", carrierId).addValue("code", code).addValue("start", start));
    }

    public void setBaseMappingPlanDescription(String code, LocalDate start, String description) {
        jdbc.update("""
                UPDATE offering_base_benefit_plan_mapping SET offering_plan_description = :name
                WHERE offering_benefit_plan_code = :code AND effective_date = :start""",
                Map.of("name", description, "code", code, "start", start));
    }

    /** FR-13 — base plan code and descriptions of a new plan (the code is part of the key, so rewrite the row). */
    public void updateBaseMapping(String planCode, LocalDate start, String basePlanCode, String baseDescription, String planDescription) {
        jdbc.update("""
                UPDATE offering_base_benefit_plan_mapping
                SET base_benefit_plan_code = :base, base_plan_description = :baseDesc, offering_plan_description = :planDesc,
                    updated_by = :by, updated_at = :at
                WHERE offering_benefit_plan_code = :code AND effective_date = :start""",
                audit().addValue("code", planCode).addValue("start", start).addValue("base", basePlanCode)
                        .addValue("baseDesc", baseDescription).addValue("planDesc", planDescription));
    }

    /** FR-13 — base plan code and description of several plans' mapping rows that start on {@code start}, in one batch. */
    public void updateBasePlans(LocalDate start, List<BasePlanUpdate> updates) {
        var by = Actor.current().id();
        var at = LocalDateTime.now(clock);
        jdbc.batchUpdate("""
                UPDATE offering_base_benefit_plan_mapping
                SET base_benefit_plan_code = :base, base_plan_description = :baseDesc, updated_by = :by, updated_at = :at
                WHERE offering_benefit_plan_code = :code AND effective_date = :start""",
                updates.stream().map(u -> (SqlParameterSource) new MapSqlParameterSource("code", u.planCode()).addValue("start", start)
                                .addValue("base", u.basePlanCode()).addValue("baseDesc", u.basePlanDescription()).addValue("by", by).addValue("at", at))
                        .toArray(SqlParameterSource[]::new));
    }

    // ---------- helpers ----------

    /** {@code table} is one of the constants above, never input. */
    private boolean inEffect(String table, String code, LocalDate on) {
        var n = jdbc.queryForObject("SELECT COUNT(*) FROM " + table
                + " WHERE offering_benefit_plan_code = :code AND effective_date <= :on AND end_date >= :on", Map.of("code", code, "on", on), Long.class);
        return n != null && n > 0;
    }

    private Optional<LocalDate> nextStart(String table, String code, LocalDate after) {
        return jdbc.queryForList("SELECT MIN(effective_date) FROM " + table
                        + " WHERE offering_benefit_plan_code = :code AND effective_date > :start", Map.of("code", code, "start", after), LocalDate.class)
                .stream().filter(Objects::nonNull).findFirst();
    }

    private MapSqlParameterSource audit() {
        return new MapSqlParameterSource().addValue("by", Actor.current().id()).addValue("at", LocalDateTime.now(clock));
    }
}

package com.trinet.hw.bss.datasetup.service.support;

import com.trinet.hw.bss.datasetup.config.SetupProperties;
import com.trinet.hw.bss.datasetup.dao.CarrierDao;
import com.trinet.hw.bss.datasetup.dao.PlanDao;
import com.trinet.hw.bss.datasetup.dto.PlanRow;
import com.trinet.hw.bss.datasetup.helper.ConfigResources;
import com.trinet.hw.bss.datasetup.helper.ResourceDef;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry.Decision;
import com.trinet.hw.bss.datasetup.model.LoadSummary.Classification;
import com.trinet.hw.bss.datasetup.util.Exchanges;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/** Rules that SQL alone cannot express: they read the BPL payload, the load summary, decisions or several tables. */
@Component
public class BuiltInRules {

    /** What a built-in rule found: offending rows, or why it did not run; expected/actual for count checks. */
    public record Outcome(List<Map<String, Object>> rows, String notRun, Object expected, Object actual) {
        static Outcome rows(List<Map<String, Object>> rows) { return new Outcome(rows, null, null, null); }
        static Outcome notRun(String why) { return new Outcome(List.of(), why, null, null); }
    }

    /** Business key of each dated table, used to find overlapping versions (DAT-02). */
    static final Map<String, List<String>> BUSINESS_KEYS = Map.ofEntries(
            Map.entry("offering_benefit_plan", List.of("offering_benefit_plan_code", "open_enrollment_quarter")),
            Map.entry("offering_rule_set", List.of("cohort_id")),
            Map.entry("offering_rule_flag", List.of("offering_rule_set_id", "rule_key")),
            Map.entry("offering_rule_config", List.of("offering_rule_set_id", "config_key")),
            Map.entry("carrier_rule", List.of("offering_rule_set_id", "offering_carrier_id", "benefit_type_code")),
            Map.entry("carrier_rule_primary", List.of("carrier_rule_id", "primary_carrier_rule_id")),
            Map.entry("bundle", List.of("name")),
            Map.entry("cohort_bundle", List.of("cohort_id", "bundle_id")),
            Map.entry("bundle_plan", List.of("bundle_id", "offering_carrier_id", "base_benefit_plan_code", "benefit_type_code")),
            Map.entry("naics_default_bundle", List.of("cohort_bundle_id", "naics_code")),
            Map.entry("disability_option", List.of("description", "region")),
            Map.entry("bundle_disability_option", List.of("bundle_id", "disability_option_id")),
            Map.entry("bundle_life_disability_default_plan", List.of("bundle_id", "benefit_type_code")),
            Map.entry("benefit_supplement_excess_option", List.of("offering_rule_set_id", "option_code")),
            Map.entry("benefit_supplement_voluntary_plan_type", List.of("offering_rule_set_id", "benefit_type_code")),
            Map.entry("offering_carrier_name", List.of("offering_carrier_id")),
            Map.entry("offering_carrier_availability", List.of("offering_carrier_id", "state_code", "postal_code", "county")),
            Map.entry("offering_base_benefit_plan_mapping", List.of("offering_benefit_plan_code")),
            Map.entry("offering_benefit_plan_regions", List.of("offering_benefit_plan_code", "region", "sub_region")));

    /** Tables without an id column: rows are told apart by effective date. */
    private static final Set<String> NO_ID = Set.of("offering_benefit_plan", "offering_carrier_name", "offering_base_benefit_plan_mapping");

    private final NamedParameterJdbcTemplate jdbc;
    private final PlanDao plans;
    private final CarrierDao carriers;
    private final SetupProperties props;
    private final Map<String, Function<RuleContext, Outcome>> rules = new LinkedHashMap<>();

    public BuiltInRules(NamedParameterJdbcTemplate jdbc, PlanDao plans, CarrierDao carriers, SetupProperties props) {
        this.jdbc = jdbc;
        this.plans = plans;
        this.carriers = carriers;
        this.props = props;
        rules.put("BPL-01", c -> payloadProblems(c, p -> p.startsWith("Response")));
        rules.put("BPL-02", c -> payloadProblems(c, p -> p.startsWith("Duplicate plan ID") || p.startsWith("Plan ID missing")));
        rules.put("BPL-03", c -> payloadProblems(c, p -> !p.startsWith("Response") && !p.startsWith("Duplicate plan ID") && !p.startsWith("Plan ID missing")));
        rules.put("BPL-04", this::everyBplPlanLanded);
        rules.put("BPL-05", c -> issuesWithCode(c, Set.of("ATTRIBUTE_CHANGED", CarrierChanges.ISSUE)));
        rules.put("BPL-06", c -> issues(c, "RETURNING_PLAN"));
        rules.put("BPL-07", this::associatedPlanMissing);
        rules.put("BPL-08", this::planCountChange);
        rules.put("FND-02", this::bplCarrierWithoutOfferingCarrier);
        rules.put("PLN-02", this::carrierMatchesBplCarrier);
        rules.put("PLN-05", this::goingAwayDecided);
        rules.put("PLN-06", this::goingAwayShare);
        rules.put("RUL-03", this::mandatoryRuleKeys);
        rules.put("BUN-07", this::requiredBenefitTypesInBundles);
        rules.put("DAT-01", c -> datedTables(c, (table, keys) -> "SELECT " + idOf(table) + " AS record, effective_date, end_date FROM " + table
                + " WHERE effective_date > end_date"));
        rules.put("DAT-02", c -> datedTables(c, this::overlapSql));
        rules.put("DAT-03", this::changedRecordsUseS);
        rules.put("DAT-04", c -> datedTables(c, (table, keys) -> "SELECT " + idOf(table) + " AS record, end_date FROM " + table
                + " WHERE end_date >= DATE '2099-01-01' AND end_date <> DATE '9999-12-31'"));
        rules.put("CMP-01", this::plansAgainstCurrentYear);
        rules.put("CMP-02", this::plansAgainstPreviousQuarter);
        rules.put("CMP-03", c -> Outcome.notRun("Comes with the comparison engine (next step)"));
        rules.put("CMP-04", this::ruleValueChanges);
        rules.put("CMP-05", c -> Outcome.notRun("Comes with the comparison engine (next step)"));
        rules.put("CMP-06", c -> Outcome.notRun("Vendor plan mapping is not in the setup schema yet"));
        rules.put("CMP-07", c -> Outcome.notRun("PeopleSoft read facade not connected"));
        rules.put("CMP-08", c -> Outcome.notRun("Waiting for OI-10 (DRT workbook source)"));
        rules.put("REC-04", this::countsMatchPreview);
        rules.put("REC-06", c -> Outcome.notRun("Comes with the comparison engine (next step)"));
    }

    public boolean has(String ruleId) {
        return rules.containsKey(ruleId);
    }

    public Outcome run(String ruleId, RuleContext c) {
        return rules.get(ruleId).apply(c);
    }

    // ---------- BPL ----------

    private Outcome payloadProblems(RuleContext c, java.util.function.Predicate<String> which) {
        if (c.payload().get() == null) return Outcome.notRun("No BPL data loaded yet");
        var s = c.setup();
        return Outcome.rows(c.payload().get().problems(s.getExchangeCode(), s.getOpenEnrollmentQuarter()).stream()
                .filter(which).map(p -> row("problem", p)).toList());
    }

    private Outcome everyBplPlanLanded(RuleContext c) {
        if (c.payload().get() == null) return Outcome.notRun("No BPL data loaded yet");
        var summary = c.summary();
        var returning = summary.issues().stream().filter(i -> i.code().equals("RETURNING_PLAN")).map(i -> i.planCode()).collect(Collectors.toSet());
        var inQuarter = Set.copyOf(jdbc.queryForList("SELECT offering_benefit_plan_code FROM offering_benefit_plan WHERE open_enrollment_quarter = :q",
                c.params(), String.class));
        var rows = new ArrayList<Map<String, Object>>();
        for (var p : c.payload().get().plans()) {
            var code = p.planId();
            if (returning.contains(code)) continue;
            if (!summary.classification().containsKey(code)) rows.add(row("plan_code", code, "problem", "Not classified"));
            else if (!inQuarter.contains(code)) rows.add(row("plan_code", code, "problem", "No plan row in the quarter"));
        }
        return Outcome.rows(rows);
    }

    private Outcome issues(RuleContext c, String code) {
        return Outcome.rows(c.summary().issues().stream().filter(i -> i.code().equals(code))
                .map(i -> row("plan_code", i.planCode(), "issue", i.message())).toList());
    }

    /** Issues of several codes; each row names its issue code, so the UI can tell them apart. */
    private Outcome issuesWithCode(RuleContext c, Set<String> codes) {
        return Outcome.rows(c.summary().issues().stream().filter(i -> codes.contains(i.code()))
                .map(i -> row("plan_code", i.planCode(), "code", i.code(), "issue", i.message())).toList());
    }

    private Outcome associatedPlanMissing(RuleContext c) {
        var associated = plans.plansOfSetup(c.setup().getId()).stream()
                .filter(p -> p.associatedPlanCode() != null).map(PlanRow::code).collect(Collectors.toSet());
        return Outcome.rows(c.summary().issues().stream()
                .filter(i -> i.code().equals("ASSOCIATED_PLAN_MISSING") && !associated.contains(i.planCode()))
                .map(i -> row("plan_code", i.planCode(), "issue", i.message())).toList());
    }

    private Outcome planCountChange(RuleContext c) {
        if (c.payload().get() == null) return Outcome.notRun("No BPL data loaded yet");
        var current = plans.activePlans(c.setup().getOpenEnrollmentQuarter(), c.setup().dayBeforeStart()).size();
        if (current == 0) return Outcome.notRun("No active plans in the current plan year to compare with");
        var bpl = c.payload().get().plans().size();
        var change = Math.abs(bpl - current) * 100.0 / current;
        var limit = props.checks().planCountChangePercent();
        List<Map<String, Object>> rows = change > limit
                ? List.of(row("bpl_plans", bpl, "current_plans", current, "change_percent", Math.round(change * 10) / 10.0)) : List.of();
        return new Outcome(rows, null, "<= " + limit + "%", "%.1f%%".formatted(change));
    }

    // ---------- benefit types, carriers and plans ----------

    private Outcome bplCarrierWithoutOfferingCarrier(RuleContext c) {
        var s = c.summary();
        var bplCarriers = s.codesOf(Classification.NEW).stream().map(s.bplCarrierOf()::get).filter(Objects::nonNull).distinct().sorted().toList();
        var mapped = carriers.idsByBplCarrier(bplCarriers).keySet();
        return Outcome.rows(bplCarriers.stream().filter(bpl -> !mapped.contains(bpl)).map(bpl -> row("bpl_carrier", bpl)).toList());
    }

    private Outcome carrierMatchesBplCarrier(RuleContext c) {
        var s = c.summary();
        var withCarrier = plans.plansOfSetup(c.setup().getId()).stream().filter(p -> p.offeringCarrierId() != null).toList();
        var allowed = carriers.idsByBplCarrier(withCarrier.stream().map(p -> s.bplCarrierOf().get(p.code())).collect(Collectors.toSet()));
        return Outcome.rows(withCarrier.stream()
                .filter(p -> !allowed.getOrDefault(s.bplCarrierOf().get(p.code()), List.of()).contains(p.offeringCarrierId()))
                .map(p -> row("plan_code", p.code(), "carrier_id", p.offeringCarrierId(), "bpl_carrier", s.bplCarrierOf().get(p.code())))
                .toList());
    }

    private Outcome goingAwayDecided(RuleContext c) {
        return Outcome.rows(c.setup().getGoingAwayPlans().stream()
                .filter(e -> e.decision() == Decision.PENDING || (e.decision() == Decision.KEPT && (e.reason() == null || e.reason().isBlank())))
                .map(e -> row("plan_code", e.planCode(), "decision", e.decision())).toList());
    }

    private Outcome goingAwayShare(RuleContext c) {
        var active = plans.activePlans(c.setup().getOpenEnrollmentQuarter(), c.setup().dayBeforeStart()).size();
        var goingAway = c.confirmed().size();
        var limit = props.checks().goingAwayWarnPercent();
        var percent = active == 0 ? 0 : goingAway * 100.0 / active;
        List<Map<String, Object>> rows = percent > limit
                ? List.of(row("going_away", goingAway, "active_plans", active, "percent", Math.round(percent * 10) / 10.0)) : List.of();
        return new Outcome(rows, null, "<= " + limit + "%", "%.1f%% (%d of %d)".formatted(percent, goingAway, active));
    }

    // ---------- configuration ----------

    private Outcome mandatoryRuleKeys(RuleContext c) {
        var required = props.checks().requiredRuleKeys();
        if (required.isEmpty()) return Outcome.notRun("No mandatory keys configured yet (OI-30)");
        var present = Set.copyOf(jdbc.queryForList("""
                SELECT f.rule_key FROM offering_rule_flag f JOIN offering_rule_set rs ON rs.id = f.offering_rule_set_id AND rs.cohort_id = :cohort
                WHERE f.effective_date <= :s AND f.end_date >= :s
                UNION
                SELECT g.config_key FROM offering_rule_config g JOIN offering_rule_set rs ON rs.id = g.offering_rule_set_id AND rs.cohort_id = :cohort
                WHERE g.effective_date <= :s AND g.end_date >= :s""", c.params(), String.class));
        return Outcome.rows(required.stream().filter(k -> !present.contains(k)).map(k -> row("missing_key", k)).toList());
    }

    private Outcome requiredBenefitTypesInBundles(RuleContext c) {
        var required = props.checks().requiredBundleBenefitTypes();
        if (required.isEmpty()) return Outcome.notRun("No required benefit types configured (OI-31)");
        var rows = new ArrayList<Map<String, Object>>();
        for (var type : required) {
            jdbc.queryForList("""
                    SELECT cb.id AS cohort_bundle_id, b.name AS bundle
                    FROM cohort_bundle cb JOIN bundle b ON b.id = cb.bundle_id
                    WHERE cb.cohort_id = :cohort AND cb.effective_date <= :s AND cb.end_date >= :s
                      AND NOT EXISTS (SELECT 1 FROM bundle_plan bp WHERE bp.bundle_id = cb.bundle_id AND bp.benefit_type_code = :type
                                      AND bp.effective_date <= :s AND bp.end_date >= :s)""",
                    copy(c.params()).addValue("type", type))
                    .forEach(r -> { var x = new LinkedHashMap<String, Object>(r); x.put("missing_benefit_type", type); rows.add(x); });
        }
        return Outcome.rows(rows);
    }

    // ---------- dates ----------

    private interface TableSql { String sql(String table, List<String> keys); }

    private Outcome datedTables(RuleContext c, TableSql sql) {
        var rows = new ArrayList<Map<String, Object>>();
        BUSINESS_KEYS.forEach((table, keys) -> jdbc.queryForList(sql.sql(table, keys), c.params())
                .forEach(r -> { var x = new LinkedHashMap<String, Object>(); x.put("table", table); x.putAll(r); rows.add(x); }));
        return Outcome.rows(rows);
    }

    private String overlapSql(String table, List<String> keys) {
        var sameKey = keys.stream().map(k -> "(a." + k + " = b." + k + " OR (a." + k + " IS NULL AND b." + k + " IS NULL))")
                .collect(Collectors.joining(" AND "));
        var pair = NO_ID.contains(table) ? "a.effective_date < b.effective_date" : "a.id < b.id";
        var shown = NO_ID.contains(table) ? "a." + keys.get(0) + " AS record, b." + keys.get(0) + " AS overlaps"
                : "a.id AS record, b.id AS overlaps";
        return "SELECT " + shown + ", a.effective_date, a.end_date, b.effective_date AS other_effective, b.end_date AS other_end FROM "
                + table + " a JOIN " + table + " b ON " + sameKey + " AND " + pair
                + " AND a.effective_date <= b.end_date AND b.effective_date <= a.end_date";
    }

    private static String idOf(String table) {
        return NO_ID.contains(table) ? BUSINESS_KEYS.get(table).get(0) : "id";
    }

    /** Versioned records this setup created or ended must start on S or end on S − 1 (BR-02). */
    private Outcome changedRecordsUseS(RuleContext c) {
        var rows = new ArrayList<Map<String, Object>>();
        var versioned = ConfigResources.ALL.stream().filter(d -> d.mode() == ResourceDef.Mode.VERSIONED).map(ResourceDef::table).toList();
        for (var table : versioned) {
            var keys = jdbc.queryForList("""
                    SELECT DISTINCT entity_key FROM audit_log
                    WHERE setup_request_id = :id AND entity_table = :t AND action IN ('CREATE', 'UPDATE')""",
                    copy(c.params()).addValue("t", table), String.class);
            var ids = keys.stream().filter(k -> k.matches("\\d+")).map(Long::valueOf).toList();
            if (ids.isEmpty()) continue;
            jdbc.queryForList("SELECT id, effective_date, end_date FROM " + table
                            + " WHERE id IN (:ids) AND effective_date <> :s AND end_date <> :s1 AND effective_date < :s",
                    copy(c.params()).addValue("ids", ids))
                    .forEach(r -> { var x = new LinkedHashMap<String, Object>(); x.put("table", table); x.putAll(r); rows.add(x); });
        }
        return Outcome.rows(rows);
    }

    // ---------- comparisons (first version; the comparison engine replaces these) ----------

    private Outcome plansAgainstCurrentYear(RuleContext c) {
        var s = c.summary();
        var rows = new ArrayList<Map<String, Object>>();
        s.codesOf(Classification.NEW).forEach(code -> rows.add(row("plan_code", code, "change", "ADDED")));
        c.confirmed().forEach(code -> rows.add(row("plan_code", code, "change", "REMOVED")));
        s.renamedTo().forEach((code, name) -> rows.add(row("plan_code", code, "change", "RENAMED", "new_name", name)));
        return Outcome.rows(rows);
    }

    private Outcome plansAgainstPreviousQuarter(RuleContext c) {
        var r = c.setup();
        var prev = Exchanges.previous(r.getExchangeCode(), r.getOpenEnrollmentQuarter());
        if (prev.isEmpty()) return Outcome.notRun("No previous quarter for " + r.getExchangeCode() + " " + r.getOpenEnrollmentQuarter());
        // Each quarter has its own plan codes, so the same plan is found by benefit type and name (BR-13, BR-14).
        Map<String, PlanRow> previous = new LinkedHashMap<>();
        plans.activePlans(prev.get(), r.getPlanYearStartDate()).forEach(p -> previous.putIfAbsent(samePlanKey(p.benefitTypeCode(), p.name()), p));
        if (previous.isEmpty()) return Outcome.notRun(prev.get() + " has no active plans to compare with");
        Map<String, PlanRow> next = new LinkedHashMap<>();
        plans.activePlans(r.getOpenEnrollmentQuarter(), r.dayBeforeStart()).stream().filter(p -> !c.confirmed().contains(p.code()))
                .forEach(p -> next.putIfAbsent(samePlanKey(p.benefitTypeCode(), c.summary().renamedTo().getOrDefault(p.code(), p.name())), p));
        plans.plansOfSetup(r.getId()).forEach(p -> next.putIfAbsent(samePlanKey(p.benefitTypeCode(), p.name()), p));
        // Differences first, then plans only in the other quarter, then plans only in this one: only the first 500 rows are kept.
        var rows = new ArrayList<Map<String, Object>>();
        var onlyHere = new ArrayList<Map<String, Object>>();
        next.forEach((key, p) -> {
            var o = previous.get(key);
            if (o == null) {
                onlyHere.add(row("plan_code", p.code(), "change", "ONLY_IN_" + r.getOpenEnrollmentQuarter()));
                return;
            }
            var differences = new ArrayList<String>();
            if (!Objects.equals(p.offeringCarrierId(), o.offeringCarrierId())) differences.add("carrier " + o.offeringCarrierId() + " → " + p.offeringCarrierId());
            if (!Objects.equals(p.situs(), o.situs())) differences.add("situs " + o.situs() + " → " + p.situs());
            if (!Objects.equals(p.planCategoryCode(), o.planCategoryCode())) differences.add("category " + o.planCategoryCode() + " → " + p.planCategoryCode());
            if (!Objects.equals(p.widelyAvailable(), o.widelyAvailable())) differences.add("widely available " + o.widelyAvailable() + " → " + p.widelyAvailable());
            if (!Objects.equals(p.bundleExclusive(), o.bundleExclusive())) differences.add("bundle exclusive " + o.bundleExclusive() + " → " + p.bundleExclusive());
            if (!differences.isEmpty()) {
                rows.add(row("plan_code", p.code(), "change", "DIFFERS", "other_plan_code", o.code(), "differences", String.join("; ", differences)));
            }
        });
        previous.forEach((key, o) -> {
            if (!next.containsKey(key)) rows.add(row("plan_code", o.code(), "change", "ONLY_IN_" + prev.get()));
        });
        rows.addAll(onlyHere);
        return Outcome.rows(rows);
    }

    /** The same plan in another quarter: benefit type and name, trimmed and ignoring case. */
    private static String samePlanKey(String benefitType, String name) {
        return benefitType + "|" + (name == null ? "" : name.trim().toUpperCase(Locale.ROOT));
    }

    private Outcome ruleValueChanges(RuleContext c) {
        return Outcome.rows(jdbc.queryForList("""
                SELECT 'offering_rule_flag' AS source_table, f.id, f.rule_key AS item_key,
                       CASE WHEN f.rule_value IS NULL THEN NULL WHEN f.rule_value THEN 'true' ELSE 'false' END AS item_value,
                       f.effective_date, f.end_date
                FROM offering_rule_flag f JOIN offering_rule_set rs ON rs.id = f.offering_rule_set_id AND rs.cohort_id = :cohort
                WHERE f.effective_date = :s OR f.end_date = :s1
                UNION ALL
                SELECT 'offering_rule_config', g.id, g.config_key, g.config_value, g.effective_date, g.end_date
                FROM offering_rule_config g JOIN offering_rule_set rs ON rs.id = g.offering_rule_set_id AND rs.cohort_id = :cohort
                WHERE (g.effective_date = :s OR g.end_date = :s1) AND UPPER(g.config_key) NOT LIKE '%FPL%'
                UNION ALL
                SELECT 'carrier_rule', cr.id, CONCAT(CAST(cr.offering_carrier_id AS CHAR(20)), ' ', cr.benefit_type_code), cr.restriction,
                       cr.effective_date, cr.end_date
                FROM carrier_rule cr JOIN offering_rule_set rs ON rs.id = cr.offering_rule_set_id AND rs.cohort_id = :cohort
                WHERE cr.effective_date = :s OR cr.end_date = :s1
                ORDER BY 1, 3""", c.params()));
    }

    private Outcome countsMatchPreview(RuleContext c) {
        var r = c.setup();
        var q = r.getOpenEnrollmentQuarter();
        var summary = c.summary();
        var renamed = summary.codesOf(Classification.CONTINUING_RENAMED);
        var expected = Map.of("NEW", summary.getCounts().get(Classification.NEW), "GOING_AWAY", (long) c.confirmed().size(),
                "CONTINUING_RENAMED", (long) renamed.size());
        var actual = Map.of(
                "NEW", (long) plans.plansOfSetup(r.getId()).size(),
                "GOING_AWAY", plans.plans(q, c.confirmed()).stream().filter(p -> r.dayBeforeStart().equals(p.endDate())).count(),
                "CONTINUING_RENAMED", renamed.stream().filter(code -> plans.nameFrom(code, q, r.getPlanYearStartDate()).isPresent()).count());
        List<Map<String, Object>> rows = expected.equals(actual) ? List.of() : List.of(row("expected", expected, "actual", actual));
        return new Outcome(rows, null, expected, actual);
    }

    // ---------- helpers ----------

    private static MapSqlParameterSource copy(MapSqlParameterSource p) {
        return new MapSqlParameterSource(p.getValues());
    }

    private static Map<String, Object> row(Object... kv) {
        var m = new LinkedHashMap<String, Object>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }
}

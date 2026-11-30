package com.trinet.hw.bss.datasetup.helper;

import static com.trinet.hw.bss.datasetup.helper.ResourceDef.Mode.IDENTITY;
import static com.trinet.hw.bss.datasetup.helper.ResourceDef.Mode.UNDATED;
import static com.trinet.hw.bss.datasetup.helper.ResourceDef.Mode.VERSIONED;
import static com.trinet.hw.bss.datasetup.helper.ResourceDef.benefitType;
import static com.trinet.hw.bss.datasetup.helper.ResourceDef.date;
import static com.trinet.hw.bss.datasetup.helper.ResourceDef.fk;
import static com.trinet.hw.bss.datasetup.helper.ResourceDef.flag;
import static com.trinet.hw.bss.datasetup.helper.ResourceDef.number;
import static com.trinet.hw.bss.datasetup.helper.ResourceDef.text;

import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.helper.ResourceDef.Child;
import com.trinet.hw.bss.datasetup.helper.ResourceDef.Type;
import com.trinet.hw.bss.datasetup.helper.ResourceDef.Validator;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Phase 04 configuration tables (PRD FR-15..FR-19, TDD 8.2 row 15). */
public final class ConfigResources {

    private static final String EFFECTIVE_ON_S = "effective_date <= ? AND end_date >= ?";

    public static final List<ResourceDef> ALL = List.of(
            new ResourceDef("cohorts", "cohort", UNDATED,
                    List.of(text("open_enrollment_quarter", 8, true)),
                    List.of(), unique("cohort", "open_enrollment_quarter", "A cohort already exists for this quarter")),

            new ResourceDef("cohort-plan-years", "cohort_plan_year", UNDATED,
                    List.of(fk("cohort_id", "cohort"), date("start_date"), date("end_date")),
                    List.of(), ConfigResources::validPlanYear),

            new ResourceDef("rule-sets", "offering_rule_set", IDENTITY,
                    List.of(fk("cohort_id", "cohort")),
                    List.of(new Child("offering_rule_flag", "offering_rule_set_id"), new Child("offering_rule_config", "offering_rule_set_id"),
                            new Child("carrier_rule", "offering_rule_set_id"), new Child("benefit_supplement_excess_option", "offering_rule_set_id"),
                            new Child("benefit_supplement_voluntary_plan_type", "offering_rule_set_id"), new Child("cohort_bundle", "offering_rule_set_id")),
                    Validator.NONE),

            new ResourceDef("rule-flags", "offering_rule_flag", VERSIONED,
                    List.of(fk("offering_rule_set_id", "offering_rule_set"), text("rule_key", 255, true), flag("rule_value"), text("description", 255, false)),
                    List.of(), Validator.NONE),

            new ResourceDef("rule-configs", "offering_rule_config", VERSIONED,
                    List.of(fk("offering_rule_set_id", "offering_rule_set"), text("config_key", 255, true), text("config_value", 255, false), text("description", 255, false)),
                    List.of(), Validator.NONE),

            new ResourceDef("carrier-rules", "carrier_rule", IDENTITY,
                    List.of(fk("offering_rule_set_id", "offering_rule_set"), fk("offering_carrier_id", "offering_carrier"), benefitType(true),
                            text("rule", 255, false), text("restriction", 16, false), flag("is_plan_deselection_available"),
                            flag("is_primary_carrier"), text("hq_state_code", 4, false)),
                    List.of(new Child("carrier_rule_primary", "carrier_rule_id"), new Child("carrier_rule_primary", "primary_carrier_rule_id")),
                    Validator.NONE),

            new ResourceDef("carrier-rule-primaries", "carrier_rule_primary", VERSIONED,
                    List.of(fk("carrier_rule_id", "carrier_rule"), fk("primary_carrier_rule_id", "carrier_rule")),
                    List.of(), ConfigResources::primaryInSameRuleSet),

            new ResourceDef("bundles", "bundle", IDENTITY,
                    List.of(text("name", 255, true), text("bundle_type", 255, false)),
                    List.of(new Child("cohort_bundle", "bundle_id"), new Child("bundle_plan", "bundle_id"),
                            new Child("bundle_life_disability_default_plan", "bundle_id"), new Child("bundle_disability_option", "bundle_id")),
                    ConfigResources::uniqueBundleName),

            new ResourceDef("cohort-bundles", "cohort_bundle", IDENTITY,
                    List.of(fk("cohort_id", "cohort"), fk("offering_rule_set_id", "offering_rule_set"), fk("bundle_id", "bundle")),
                    List.of(new Child("naics_default_bundle", "cohort_bundle_id")),
                    ConfigResources::ruleSetOfCohort),

            new ResourceDef("bundle-plans", "bundle_plan", VERSIONED,
                    List.of(fk("bundle_id", "bundle"), fk("offering_carrier_id", "offering_carrier"),
                            text("base_benefit_plan_code", 32, true), benefitType(true)),
                    List.of(), ConfigResources::basePlanExists),

            new ResourceDef("naics-default-bundles", "naics_default_bundle", VERSIONED,
                    List.of(fk("cohort_bundle_id", "cohort_bundle"), text("naics_code", 80, true)),
                    List.of(), Validator.NONE),

            new ResourceDef("disability-options", "disability_option", IDENTITY,
                    List.of(text("description", 255, false), text("region", 10, false), flag("is_standalone"),
                            text("offered_group_type_code", 10, false), number("display_sequence", Type.LONG, false)),
                    List.of(new Child("bundle_disability_option", "disability_option_id")),
                    Validator.NONE),

            new ResourceDef("disability-option-plans", "disability_option_plan", UNDATED,
                    List.of(fk("disability_option_id", "disability_option"), benefitType(true), text("offering_benefit_plan_code", 24, true),
                            text("description", 255, false), text("short_description", 255, false), flag("is_employee_paid"),
                            flag("is_primary_plan"), flag("is_tax_free")),
                    List.of(), ConfigResources::planInQuarter),

            new ResourceDef("bundle-disability-options", "bundle_disability_option", VERSIONED,
                    List.of(fk("bundle_id", "bundle"), fk("disability_option_id", "disability_option")),
                    List.of(), Validator.NONE),

            new ResourceDef("life-disability-default-plans", "bundle_life_disability_default_plan", VERSIONED,
                    List.of(fk("bundle_id", "bundle"), benefitType(true), text("offering_benefit_plan_code", 24, true)),
                    List.of(), ConfigResources::planInQuarter),

            new ResourceDef("excess-options", "benefit_supplement_excess_option", VERSIONED,
                    List.of(fk("offering_rule_set_id", "offering_rule_set"), text("option_code", 20, false), text("excess_option_description", 255, false)),
                    List.of(), Validator.NONE),

            new ResourceDef("voluntary-plan-types", "benefit_supplement_voluntary_plan_type", VERSIONED,
                    List.of(fk("offering_rule_set_id", "offering_rule_set"), benefitType(false), text("description", 255, false),
                            number("display_order", Type.INT, true)),
                    List.of(), Validator.NONE));

    private static final Map<String, ResourceDef> BY_PATH = ALL.stream().collect(Collectors.toMap(ResourceDef::path, Function.identity()));
    private static final Map<String, ResourceDef> BY_TABLE = ALL.stream().collect(Collectors.toMap(ResourceDef::table, Function.identity()));

    private ConfigResources() {}

    public static ResourceDef byPath(String path) {
        var def = BY_PATH.get(path);
        if (def == null) throw ApiException.notFound("Resource " + path);
        return def;
    }

    public static Optional<ResourceDef> byTable(String table) {
        return Optional.ofNullable(BY_TABLE.get(table));
    }

    // ---------- table-specific rules ----------

    private static Validator unique(String table, String column, String message) {
        return (row, id, ctx) -> {
            var n = ctx.jdbc().queryForObject("SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ? AND id <> ?",
                    Long.class, row.get(column), otherThan(id));
            if (n > 0) throw ApiException.field(ResourceDef.camel(column), message);
        };
    }

    private static void validPlanYear(Map<String, Object> row, Long id, ResourceDef.Ctx ctx) {
        var start = (LocalDate) row.get("start_date");
        var end = (LocalDate) row.get("end_date");
        if (end.isBefore(start)) throw ApiException.field("endDate", "End date must be on or after the start date");
        var n = ctx.jdbc().queryForObject("SELECT COUNT(*) FROM cohort_plan_year WHERE cohort_id = ? AND start_date = ? AND id <> ?",
                Long.class, row.get("cohort_id"), start, otherThan(id));
        if (n > 0) throw ApiException.field("startDate", "This cohort already has a plan year starting " + start);
    }

    /** FR-17: a primary link joins two carrier rules of the same rule set. */
    private static void primaryInSameRuleSet(Map<String, Object> row, Long id, ResourceDef.Ctx ctx) {
        var rule = row.get("carrier_rule_id");
        var primary = row.get("primary_carrier_rule_id");
        if (rule.equals(primary)) throw ApiException.field("primaryCarrierRuleId", "A carrier rule cannot be its own primary");
        var sets = ctx.jdbc().queryForList("SELECT DISTINCT offering_rule_set_id FROM carrier_rule WHERE id IN (?, ?)", Long.class, rule, primary);
        if (sets.size() != 1) throw ApiException.field("primaryCarrierRuleId", "Both carrier rules must belong to the same rule set");
    }

    /** FR-18: bundle names are unique among bundles in effect for the new plan year. */
    private static void uniqueBundleName(Map<String, Object> row, Long id, ResourceDef.Ctx ctx) {
        var n = ctx.jdbc().queryForObject("SELECT COUNT(*) FROM bundle WHERE UPPER(TRIM(name)) = UPPER(TRIM(?)) AND id <> ? AND " + EFFECTIVE_ON_S,
                Long.class, row.get("name"), otherThan(id), ctx.s(), ctx.s());
        if (n > 0) throw ApiException.field("name", "A bundle with this name already exists");
    }

    /** The rule set of a cohort bundle must belong to the same cohort (DDL composite key). */
    private static void ruleSetOfCohort(Map<String, Object> row, Long id, ResourceDef.Ctx ctx) {
        var n = ctx.jdbc().queryForObject("SELECT COUNT(*) FROM offering_rule_set WHERE id = ? AND cohort_id = ?",
                Long.class, row.get("offering_rule_set_id"), row.get("cohort_id"));
        if (n == 0) throw ApiException.field("offeringRuleSetId", "The rule set does not belong to this cohort");
    }

    /** FR-18 / V-09: a bundle plan points to a base plan that exists in the base mapping on S. */
    private static void basePlanExists(Map<String, Object> row, Long id, ResourceDef.Ctx ctx) {
        var n = ctx.jdbc().queryForObject("SELECT COUNT(*) FROM offering_base_benefit_plan_mapping WHERE base_benefit_plan_code = ? AND " + EFFECTIVE_ON_S,
                Long.class, row.get("base_benefit_plan_code"), ctx.s(), ctx.s());
        if (n == 0) throw ApiException.field("baseBenefitPlanCode", "Base plan " + row.get("base_benefit_plan_code") + " is not in the base plan mapping");
    }

    /** FR-19: referenced plans must exist in the setup's quarter. */
    private static void planInQuarter(Map<String, Object> row, Long id, ResourceDef.Ctx ctx) {
        var code = row.get("offering_benefit_plan_code");
        var n = ctx.jdbc().queryForObject("SELECT COUNT(*) FROM offering_benefit_plan WHERE offering_benefit_plan_code = ? AND open_enrollment_quarter = ?",
                Long.class, code, ctx.setup().getOpenEnrollmentQuarter());
        if (n == 0) throw ApiException.field("offeringBenefitPlanCode", "Plan " + code + " is not in quarter " + ctx.setup().getOpenEnrollmentQuarter());
    }

    /** Id to exclude in uniqueness checks: the row being changed, or none (-1) while creating. */
    private static long otherThan(Long id) {
        return id == null ? -1L : id;
    }
}

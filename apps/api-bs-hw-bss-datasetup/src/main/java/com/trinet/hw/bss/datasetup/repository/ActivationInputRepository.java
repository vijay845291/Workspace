package com.trinet.hw.bss.datasetup.repository;

import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.helper.ConfigResources;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Every row a setup's activation depends on, grouped by name (FR-29 fingerprint input). */
@Repository
@RequiredArgsConstructor
public class ActivationInputRepository {

    private final NamedParameterJdbcTemplate jdbc;

    /**
     * The setup's plans and their children, the benefit type and carrier data, and every configuration row in effect on the plan year
     * start date or ending the day before it.
     */
    public Map<String, List<Map<String, Object>>> rowsOf(SetupRequest r) {
        var p = new MapSqlParameterSource()
                .addValue("id", r.getId())
                .addValue("q", r.getOpenEnrollmentQuarter())
                .addValue("s", r.getPlanYearStartDate())
                .addValue("sMinus1", r.dayBeforeStart());
        var rows = new LinkedHashMap<String, List<Map<String, Object>>>();
        rows.put("plans", jdbc.queryForList("SELECT * FROM offering_benefit_plan WHERE setup_request_id = :id OR open_enrollment_quarter = :q", p));
        rows.put("names", jdbc.queryForList("SELECT * FROM offering_benefit_plan_name WHERE open_enrollment_quarter = :q AND effective_date = :s", p));
        rows.put("regions", jdbc.queryForList("""
                SELECT g.* FROM offering_benefit_plan_regions g
                JOIN offering_benefit_plan b ON b.offering_benefit_plan_code = g.offering_benefit_plan_code AND b.setup_request_id = :id
                WHERE g.effective_date = :s""", p));
        rows.put("baseMappings", jdbc.queryForList("SELECT * FROM offering_base_benefit_plan_mapping WHERE effective_date = :s", p));
        rows.put("benefitTypes", jdbc.queryForList("SELECT * FROM benefit_type", p));
        rows.put("carriers", jdbc.queryForList("SELECT * FROM offering_carrier", p));
        rows.put("carrierNames", jdbc.queryForList("SELECT * FROM offering_carrier_name WHERE end_date >= :sMinus1", p));
        rows.put("availability", jdbc.queryForList("SELECT * FROM offering_carrier_availability WHERE end_date >= :sMinus1", p));
        for (var def : ConfigResources.ALL) {
            rows.put(def.table(), jdbc.queryForList("SELECT * FROM " + def.table() + (def.dated() ? " WHERE end_date >= :sMinus1" : ""), p));
        }
        return rows;
    }
}

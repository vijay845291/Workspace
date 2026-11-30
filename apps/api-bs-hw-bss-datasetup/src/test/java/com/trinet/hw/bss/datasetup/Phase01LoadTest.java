package com.trinet.hw.bss.datasetup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trinet.hw.bss.datasetup.client.MockBplClient;
import com.trinet.hw.bss.datasetup.config.SetupProperties.MockBehaviour;
import com.trinet.hw.bss.datasetup.event.SetupEvents;
import com.trinet.hw.bss.datasetup.service.LoadService;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Phase 01 acceptance criteria: AC-01..AC-10, AC-37, AC-43, AC-44 (PRD section 9). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase01LoadTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired LoadService loads;
    @Autowired MockBplClient bpl;
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean SetupEvents events;

    @Test
    void windowRulesAndRoles() throws Exception {
        call("ADMIN", post("/v1/setup/windows"), """
                {"exchange":"TN-III","quarter":"Q3","planYear":2027,"openDate":"2026-05-01","closeDate":"2026-04-01"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:bss-setup:error:validation-failed"))
                .andExpect(jsonPath("$.errors.closeDate").value("Close date must be on or after the open date"));
        call("ADMIN", post("/v1/setup/windows"), """
                {"exchange":"TN-III","quarter":"Q4","planYear":2027,"openDate":"2026-07-01","closeDate":"2026-10-02"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.closeDate", containsString("at most 3 months")));
        call("ADMIN", post("/v1/setup/windows"), """
                {"exchange":"TN-III","quarter":"AC","planYear":2027,"openDate":"2026-01-01","closeDate":"2026-02-01"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.quarter").exists());
        call("CDM", post("/v1/setup/windows"), """
                {"exchange":"TN-III","quarter":"Q3","planYear":2027,"openDate":"2026-01-01","closeDate":"2026-02-01"}""")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("urn:bss-setup:error:forbidden"));
    }

    @Test
    void createIsRefusedOutsideTheWindowAndForBusinessUsers() throws Exception {
        var today = LocalDate.now();
        createWindow("Q2", 2027, today.minusMonths(2), today.minusMonths(1));
        call("CDM", post("/v1/setup"), request("Q2", 2027))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("urn:bss-setup:error:window-not-open"))
                .andExpect(jsonPath("$.detail", containsString("closed")));
        call("BUSINESS", post("/v1/setup"), request("Q1", 2027)).andExpect(status().isForbidden());
        mvc.perform(get("/v1/setup")).andExpect(status().isUnauthorized());
    }

    @Test
    void loadClassifiesPlansSuggestsCarriersAndKeepsNewPlansInactive() throws Exception {
        createWindow(2027);
        var id = create("Q1", 2027);
        call("CDM", post("/v1/setup"), request("Q1", 2027))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("urn:bss-setup:error:scope-already-open"));

        assertThat(loads.loadNextPending()).contains(id);

        var setupId = String.valueOf(id);
        call("VIEWER", get("/v1/setup/" + id), null)
                .andExpect(jsonPath("$.status").value("MAPPING"))
                .andExpect(jsonPath("$.currentPhase").value("P02"))
                .andExpect(jsonPath("$.quarter").value("Q1"))
                .andExpect(jsonPath("$.planYearEnd").value("2027-12-31"));
        call("VIEWER", get("/v1/setup/" + id + "/load-summary"), null)
                .andExpect(jsonPath("$.counts.NEW").value(7))
                .andExpect(jsonPath("$.counts.CONTINUING").value(6))
                .andExpect(jsonPath("$.counts.CONTINUING_RENAMED").value(1))
                .andExpect(jsonPath("$.counts.GOING_AWAY").value(1))
                .andExpect(jsonPath("$.newBenefitTypes[0]").value("VIS2"))
                .andExpect(jsonPath("$.unmappedBplCarriers[0]").value("HighMark"))
                .andExpect(jsonPath("$.plansWithoutCarrier").value(2));
        call("VIEWER", get("/v1/setup/plan-mapping/going-away").param("setupId", setupId), null)
                .andExpect(jsonPath("$.content[0].code").value("AE-3999"))
                .andExpect(jsonPath("$.content[0].decision").value("PENDING"));
        call("VIEWER", get("/v1/setup/plan-mapping/summary").param("setupId", setupId), null)
                .andExpect(jsonPath("$.newPlans.total").value(7))
                .andExpect(jsonPath("$.newPlans.withoutCarrier").value(2))
                .andExpect(jsonPath("$.continuingPlans.renamed").value(1))
                .andExpect(jsonPath("$.goingAway.pending").value(1));
        call("VIEWER", get("/v1/setup/plan-mapping/new").param("setupId", setupId).param("sort", "foo"), null)
                .andExpect(status().isBadRequest());

        var newPlans = body(call("VIEWER", get("/v1/setup/plan-mapping/new").param("setupId", setupId), null));
        assertThat(newPlans.get("page").get("totalElements").asInt()).isEqualTo(7);
        assertPlan(newPlans, "KP-1101", 1, "AVAILABILITY_STATE");
        // KP-1003 is the Q1 code for the plan Q2 offers as KP-7001 (same type and name): carrier taken from Q2
        assertPlan(newPlans, "KP-1003", 2, "OTHER_QUARTER");
        assertPlan(newPlans, "AE-3101", 3, "SINGLE_MAPPING");
        assertPlan(newPlans, "KP-1102", null, "UNRESOLVED");
        assertThat(plan(newPlans, "AE-3102").get("associatedPlanCode").asText()).isEqualTo("AE-3101");
        assertThat(plan(newPlans, "VS-5101").get("benefitType").get("code").asText()).isEqualTo("VIS2");
        assertThat(plan(newPlans, "KP-1101").get("effectiveFrom").asText()).isEqualTo("2027-01-01");
        assertThat(plan(newPlans, "KP-1101").get("status").asText()).isEqualTo("PENDING");
        assertThat(plan(newPlans, "KP-1101").get("carrier").get("name").asText()).isNotBlank();
        call("VIEWER", get("/v1/setup/plan-mapping/continue").param("setupId", setupId).param("renamed", "true"), null)
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].code").value("KP-1001"))
                .andExpect(jsonPath("$.content[0].newName").value("Kaiser Gold HMO 2027"));

        // BR-06: new plans exist but are not active until the setup is activated
        assertThat(count("SELECT COUNT(*) FROM offering_benefit_plan WHERE setup_request_id = ?", id)).isEqualTo(7);
        assertThat(count("SELECT COUNT(*) FROM v_offering_benefit_plan_active WHERE setup_request_id = ?", id)).isZero();
        // BR-05 rename: name row from S, plan row untouched; going-away plan untouched until activation
        assertThat(jdbc.queryForObject("SELECT name FROM offering_benefit_plan WHERE offering_benefit_plan_code = 'KP-1001' AND open_enrollment_quarter = 'Q1'", String.class))
                .isEqualTo("Kaiser HMO Gold");
        assertThat(jdbc.queryForObject("SELECT name FROM offering_benefit_plan_name WHERE offering_benefit_plan_code = 'KP-1001' AND effective_date = ?", String.class, LocalDate.of(2027, 1, 1)))
                .isEqualTo("Kaiser Gold HMO 2027");
        assertThat(jdbc.queryForObject("SELECT end_date FROM offering_benefit_plan WHERE offering_benefit_plan_code = 'AE-3999'", LocalDate.class))
                .isEqualTo(LocalDate.of(9999, 12, 31));
        // BR-12: status changes and creations are audited
        assertThat(count("SELECT COUNT(*) FROM audit_log WHERE setup_request_id = ? AND action = 'STATUS'", id)).isEqualTo(2);

        transitionsKeepTheirGuards(id);
        completeFoundation(id);
        goingAwayInBulk(id);
        basePlansInBulk(id);
    }

    /** FND-02 passes once HighMark has an offering carrier; the plan mapping writes below need Phase 03. */
    private void completeFoundation(long id) throws Exception {
        call("CDM", post("/v1/setup/carrier").param("setupId", String.valueOf(id)), """
                {"name":"HighMark Pennsylvania","bplCarrier":"HighMark"}""").andExpect(status().isCreated());
        call("CDM", post("/v1/setup/" + id + "/transitions"), """
                {"event":"COMPLETE_PHASE","phase":"P02"}""").andExpect(status().isOk()).andExpect(jsonPath("$.currentPhase").value("P03"));
    }

    /** WO-12 B1 (design A1, A2): bulk decisions and manual entries, all or nothing, one audit entry per plan. */
    private void goingAwayInBulk(long id) throws Exception {
        var setupId = String.valueOf(id);
        var goingAway = "/v1/setup/plan-mapping/going-away";
        call("CDM", patch(goingAway).param("setupId", setupId), """
                {"planCodes":["AE-3999","XX-0000"],"decision":"CONFIRMED"}""").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.plans[0]").value("XX-0000"));
        call("CDM", patch(goingAway).param("setupId", setupId), """
                {"planCodes":["AE-3999"],"decision":"KEPT"}""").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:bss-setup:error:reason-required"));
        call("CDM", post(goingAway).param("setupId", setupId), """
                {"planCodes":["DD-4001","KP-1101"],"reason":"Carrier withdraws"}""").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.plans[0]").value("KP-1101"));
        call("CDM", post(goingAway).param("setupId", setupId), """
                {"planCodes":["DD-4001","VS-5001"],"reason":"Carrier withdraws"}""").andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].decision").value("CONFIRMED"))
                .andExpect(jsonPath("$[0].source").value("MANUAL"))
                .andExpect(jsonPath("$[0].endsOn").value("2026-12-31"));
        call("CDM", post(goingAway).param("setupId", setupId), """
                {"planCodes":["DD-4001"],"reason":"again"}""").andExpect(status().isConflict())
                .andExpect(jsonPath("$.plans[0]").value("DD-4001"));
        call("CDM", patch(goingAway).param("setupId", setupId), """
                {"planCodes":["AE-3999","DD-4001","VS-5001"],"decision":"KEPT","reason":"BPL confirmed the plans continue"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.decision == 'KEPT')].code", hasItems("AE-3999", "DD-4001", "VS-5001")));
        call("CDM", put(goingAway + "/AE-3999").param("setupId", setupId), """
                {"decision":"PENDING"}""").andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("PENDING"))
                .andExpect(jsonPath("$.reason").doesNotExist());
        assertThat(count("SELECT COUNT(*) FROM audit_log WHERE setup_request_id = ? AND entity_table = 'going_away_plans'", id)).isEqualTo(6);
    }

    /** WO-12 B3 (design G1, G2): the base-mappings CSV gives a result per row; the bulk PATCH changes all plans or none. */
    private void basePlansInBulk(long id) throws Exception {
        var csv = """
                plan_code,base_plan_code,base_plan_description
                " kp-1101 ",B-KP-1101-X,Kaiser HMO Platinum 2027
                AE-3101,B-AE-3101,Aetna PPO 250
                ZZ-9999,B-1,Unknown plan
                DD-4001,B-1,Continuing plan
                KP-1101,B-2,Second line for the same plan
                AE-3102,,No base plan code
                """;
        var file = new MockMultipartFile("file", "base.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
        var setupId = String.valueOf(id);
        call("CDM", multipart("/v1/setup/plan-mapping/new/base-plans/import").file(file).param("setupId", setupId), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(1))
                .andExpect(jsonPath("$.skipped").value(1))
                .andExpect(jsonPath("$.rejected").value(4))
                .andExpect(jsonPath("$.rows[1].reason").value("No change"))
                .andExpect(jsonPath("$.rows[4].reason", containsString("already on line 2")));
        var plans = "/v1/setup/plan-mapping/new";
        call("CDM", patch(plans).param("setupId", setupId), """
                {"planCodes":["AE-3101","AE-3001"],"baseMapping":{"basePlanCode":"B-AE-NEW","basePlanDescription":"Aetna PPO 2027"}}""")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.plans[0]").value("AE-3001"));
        call("CDM", patch(plans).param("setupId", setupId), """
                {"planCodes":["AE-3101","AE-3102"],"baseMapping":{"basePlanCode":"B-AE-NEW","basePlanDescription":"Aetna PPO 2027"}}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[1].basePlan.code").value("B-AE-NEW"));
        var newPlans = body(call("VIEWER", get(plans).param("setupId", setupId), null));
        assertThat(plan(newPlans, "KP-1101").get("basePlan").get("code").asText()).isEqualTo("B-KP-1101-X");
        assertThat(plan(newPlans, "AE-3101").get("basePlan").get("description").asText()).isEqualTo("Aetna PPO 2027");
    }

    /** One endpoint for every workflow event, with today's permissions, field rules and state guards. */
    private void transitionsKeepTheirGuards(long id) throws Exception {
        var transitions = "/v1/setup/" + id + "/transitions";
        call("VIEWER", post(transitions), """
                {"event":"COMPLETE_PHASE","phase":"P02"}""").andExpect(status().isForbidden());
        call("BUSINESS", post(transitions), """
                {"event":"RETRY"}""").andExpect(status().isForbidden()).andExpect(jsonPath("$.type").value("urn:bss-setup:error:forbidden"));
        call("CDM", post(transitions), """
                {"event":"COMPLETE_PHASE"}""").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.phase").exists());
        call("CDM", post(transitions), """
                {"event":"COMPLETE_PHASE","phase":"P02","reason":"not used"}""")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.reason").exists());
        call("CDM", post(transitions), """
                {"event":"RETURN","targetPhase":"P02"}""")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.type").value("urn:bss-setup:error:reason-required"));
        call("CDM", post(transitions), """
                {"event":"APPROVE"}""").andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("urn:bss-setup:error:invalid-transition"));
        // FND-02: HighMark has no offering carrier, so Phase 02 cannot be completed (E2)
        call("CDM", post(transitions), """
                {"event":"COMPLETE_PHASE","phase":"P02"}""").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.type").value("urn:bss-setup:error:exit-checks-failed"))
                .andExpect(jsonPath("$.checks[0].severity").value("BLOCKING"));
        call("VIEWER", get("/v1/setup/" + id), null).andExpect(jsonPath("$.currentPhase").value("P02"));
        call("VIEWER", get("/v1/setup/" + id + "/phase-history"), null)
                .andExpect(jsonPath("$[0].type").value("STATUS"))
                .andExpect(jsonPath("$[0].to").exists());
    }

    @Test
    void invalidBplResponseFailsWithNothingLoaded() throws Exception {
        createWindow(2028);
        var id = create("Q1", 2028);
        bpl.setBehaviour(MockBehaviour.INVALID);
        try {
            loads.loadNextPending();
        } finally {
            bpl.setBehaviour(MockBehaviour.NORMAL);
        }
        call("VIEWER", get("/v1/setup/" + id), null)
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.failureCause", containsString("Duplicate plan ID")));
        assertThat(count("SELECT COUNT(*) FROM offering_benefit_plan WHERE setup_request_id = ?", id)).isZero();
        verify(events).publish(eq(SetupEvents.Verb.Failed), any());
    }

    @Test
    void unavailableBplFailsTheSetup() throws Exception {
        createWindow(2029);
        var id = create("Q1", 2029);
        bpl.setBehaviour(MockBehaviour.UNAVAILABLE);
        try {
            loads.loadNextPending();
        } finally {
            bpl.setBehaviour(MockBehaviour.NORMAL);
        }
        call("VIEWER", get("/v1/setup/" + id), null)
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.failureCause", containsString("HTTP 503")));
    }

    /** AC-56 (FR-46) on the demo data: TN-III Q1 2026 is live (migrated, no setup); other quarters are not set up. */
    @Test
    void liveOfferingShowsOnlyWhatIsLive() throws Exception {
        call("VIEWER", get("/v1/setup/offering").param("planYear", "2026"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.planYear").value(2026))
                .andExpect(jsonPath("$.availableYears", hasItems(2026)))
                .andExpect(jsonPath("$.tiles.length()").value(9))
                .andExpect(jsonPath("$.tiles[3].quarter").value("Q1"))
                .andExpect(jsonPath("$.tiles[3].status").value("LIVE"))
                .andExpect(jsonPath("$.tiles[3].counts.plans").value(8))
                .andExpect(jsonPath("$.tiles[3].counts.carriers").value(5))
                .andExpect(jsonPath("$.tiles[3].counts.bundles").value(2))
                .andExpect(jsonPath("$.tiles[3].counts.rules").value(5))
                .andExpect(jsonPath("$.tiles[4].status").value("NOT_SET_UP"))
                .andExpect(jsonPath("$.tiles[4].counts").doesNotExist());
        var q1 = new String[] {"exchange", "TN-III", "quarter", "Q1", "planYear", "2026"};
        call("VIEWER", scoped(get("/v1/setup/live-plans"), q1), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(8))
                .andExpect(jsonPath("$.content[0].benefitType.code").exists())
                .andExpect(jsonPath("$.content[0].regions").isArray())
                .andExpect(jsonPath("$.content[0].classification").doesNotExist());
        call("VIEWER", scoped(get("/v1/setup/carrier"), q1), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].planCount").exists());
        call("VIEWER", scoped(get("/v1/setup/bundle"), q1), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].quarters[0].cohort.quarter").value("Q1"))
                .andExpect(jsonPath("$[0].planCount").exists());
        call("VIEWER", scoped(get("/v1/setup/cohort"), q1), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].quarter").value("Q1"))
                .andExpect(jsonPath("$[0].planYears.length()").value(1));
        call("VIEWER", scoped(get("/v1/setup/rules/rule-sets"), q1), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cohort.quarter").value("Q1"));
        call("VIEWER", scoped(get("/v1/setup/rules/carrier-rules"), q1), null).andExpect(status().isOk());
        call("VIEWER", scoped(get("/v1/setup/life-disability/options"), q1), null).andExpect(status().isOk());
        call("VIEWER", scoped(get("/v1/setup/supplements/excess-options"), q1), null).andExpect(status().isOk());
        call("VIEWER", scoped(get("/v1/setup/supplements/voluntary-plan-types"), q1), null).andExpect(status().isOk());
        call("VIEWER", get("/v1/setup/bundle"), null).andExpect(status().isBadRequest());
        call("VIEWER", get("/v1/setup/live-plans").param("exchange", "TN-III").param("quarter", "Q2").param("planYear", "2026"), null)
                .andExpect(status().isNotFound());
        call("VIEWER", get("/v1/setup/carrier").param("exchange", "TN-IX").param("quarter", "Q1").param("planYear", "2026"), null)
                .andExpect(status().isBadRequest());
        // C-6: a service account reads the active plans of a quarter only
        call("SERVICE", get("/v1/setup/active-plans").param("quarter", "Q1").param("asOf", "2026-01-01"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(8));
        call("SERVICE", scoped(get("/v1/setup/live-plans"), q1), null).andExpect(status().isForbidden());
        // D-34: the old paths are gone
        call("VIEWER", get("/v1/setups"), null).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("urn:bss-setup:error:not-found"));
        call("VIEWER", get("/v1/plans"), null).andExpect(status().isNotFound());
        call("ADMIN", put("/v1/setup/validation-rules/PLN-01"), "{}").andExpect(status().isMethodNotAllowed());
    }

    private static MockHttpServletRequestBuilder scoped(MockHttpServletRequestBuilder req, String... nameValues) {
        for (int i = 0; i < nameValues.length; i += 2) req.param(nameValues[i], nameValues[i + 1]);
        return req;
    }

    // ---------- helpers ----------

    private long create(String quarter, int year) throws Exception {
        return body(call("CDM", post("/v1/setup"), request(quarter, year)).andExpect(status().isCreated()))
                .get("id").asLong();
    }

    /** An open TN-III Q1 window for the plan year: from today, two months long (FR-01 allows at most three). */
    private void createWindow(int year) throws Exception {
        var today = LocalDate.now();
        createWindow("Q1", year, today, today.plusMonths(2));
    }

    private void createWindow(String quarter, int year, LocalDate open, LocalDate close) throws Exception {
        call("ADMIN", post("/v1/setup/windows"), """
                {"exchange":"TN-III","quarter":"%s","planYear":%d,"openDate":"%s","closeDate":"%s"}"""
                .formatted(quarter, year, open, close)).andExpect(status().isCreated());
    }

    private static String request(String quarter, int year) {
        return """
                {"exchange":"TN-III","quarter":"%s","planYear":%d,"planYearStart":"%d-01-01"}"""
                .formatted(quarter, year, year);
    }

    private ResultActions call(String role, MockHttpServletRequestBuilder req, String body)
            throws Exception {
        req.header("X-User-Id", role.toLowerCase() + "-user").header("X-User-Role", role);
        if (body != null) req.contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(req);
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private static JsonNode plan(JsonNode page, String code) {
        for (var p : page.get("content")) if (code.equals(p.get("code").asText())) return p;
        throw new AssertionError("plan " + code + " not in page");
    }

    private static void assertPlan(JsonNode page, String code, Integer carrier, String source) {
        var p = plan(page, code);
        assertThat(p.get("carrierSource").asText()).isEqualTo(source);
        if (carrier == null) assertThat(p.has("carrier")).isFalse();
        else assertThat(p.get("carrier").get("id").asInt()).isEqualTo(carrier);
    }

    private long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }
}

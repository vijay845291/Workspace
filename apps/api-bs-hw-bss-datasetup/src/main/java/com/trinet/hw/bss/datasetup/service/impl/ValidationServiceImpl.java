package com.trinet.hw.bss.datasetup.service.impl;

import com.trinet.hw.bss.datasetup.client.SnapshotStore;
import com.trinet.hw.bss.datasetup.config.SetupProperties;
import com.trinet.hw.bss.datasetup.dao.RuleDao;
import com.trinet.hw.bss.datasetup.dao.SetupRequestDao;
import com.trinet.hw.bss.datasetup.dao.ValidationRunDao;
import com.trinet.hw.bss.datasetup.dto.RunDetail;
import com.trinet.hw.bss.datasetup.dto.RunSummary;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.exception.ErrorCode;
import com.trinet.hw.bss.datasetup.helper.ResourceDef;
import com.trinet.hw.bss.datasetup.model.CheckResult;
import com.trinet.hw.bss.datasetup.model.CheckResult.Result;
import com.trinet.hw.bss.datasetup.model.Evaluated;
import com.trinet.hw.bss.datasetup.model.LoadSummary;
import com.trinet.hw.bss.datasetup.model.LoadSummary.Classification;
import com.trinet.hw.bss.datasetup.model.Report;
import com.trinet.hw.bss.datasetup.model.RequestStatus;
import com.trinet.hw.bss.datasetup.model.Rule;
import com.trinet.hw.bss.datasetup.model.Rule.Trigger;
import com.trinet.hw.bss.datasetup.model.Stage;
import com.trinet.hw.bss.datasetup.service.ValidationService;
import com.trinet.hw.bss.datasetup.service.support.BuiltInRules;
import com.trinet.hw.bss.datasetup.service.support.RuleContext;
import com.trinet.hw.bss.datasetup.util.Exchanges;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import javax.sql.DataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.function.SingletonSupplier;

/**
 * Runs the live rules of a stage for one setup (TDD 8.1.7). SQL rules run read-only with a statement timeout and a
 * row cap; a rule that fails to run is recorded as ERROR and blocks like a failure. Runs can be stored
 * (validation_run / validation_result) or be dry runs (manual checks, rule test-runs).
 */
@Slf4j
@Service
public class ValidationServiceImpl implements ValidationService {

    public static final int MAX_ROWS = 500;

    private final RuleDao rules;
    private final BuiltInRules builtIns;
    private final ValidationRunDao runs;
    private final SnapshotStore snapshots;
    private final SetupRequestDao requests;
    private final NamedParameterJdbcTemplate readOnly;
    private final TransactionTemplate readOnlyTx;
    private final Clock clock;

    public ValidationServiceImpl(RuleDao rules, BuiltInRules builtIns, ValidationRunDao runs, SnapshotStore snapshots,
                                 SetupRequestDao requests, DataSource dataSource, PlatformTransactionManager txManager,
                                 SetupProperties props, Clock clock) {
        this.rules = rules;
        this.builtIns = builtIns;
        this.runs = runs;
        this.snapshots = snapshots;
        this.requests = requests;
        var template = new JdbcTemplate(dataSource);
        template.setQueryTimeout((int) props.checks().statementTimeout().toSeconds());
        template.setMaxRows(MAX_ROWS + 1);
        this.readOnly = new NamedParameterJdbcTemplate(template);
        this.readOnlyTx = new TransactionTemplate(txManager);
        this.readOnlyTx.setReadOnly(true);
        this.clock = clock;
    }

    @Override
    @Transactional
    public Report runManual(Long setupRequestId, Stage stage, String area) {
        var setup = requests.findById(setupRequestId).orElseThrow(() -> ApiException.notFound("Setup " + setupRequestId));
        if (setup.getLoadSummary() == null) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "Validation runs once BPL data is loaded");
        }
        return run(setup, stage, Trigger.MANUAL, area, true);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RunSummary> runs(Long setupRequestId, int limit) {
        return runs.forSetup(setupRequestId, Math.min(limit, 200));
    }

    @Override
    @Transactional(readOnly = true)
    public RunDetail runDetail(Long runId) {
        return runs.detail(runId).orElseThrow(() -> ApiException.notFound("Validation run " + runId));
    }

    @Override
    public Report run(SetupRequest setup, Stage stage, Trigger trigger, String area, boolean store) {
        var selected = rules.live().stream()
                .filter(r -> r.runsIn(stage))
                .filter(r -> area == null || area.isBlank() || r.area().equalsIgnoreCase(area))
                .toList();
        var started = LocalDateTime.now(clock);
        var ctx = context(setup);
        var results = new ArrayList<Evaluated>();
        for (var rule : selected) results.add(evaluate(rule, ctx));
        Long runId = store ? runs.save(setup.getId(), trigger, stage, area, started, results) : null;
        return new Report(stage.name(), started, results.stream().map(Evaluated::check).toList(), runId);
    }

    @Override
    @Transactional
    public int runNightly() {
        var latest = requests.findLatestLoadedPerScope(RequestStatus.CANCELLED);
        latest.forEach(r -> {
            var report = run(r, Stage.NIGHTLY, Trigger.NIGHTLY, null, true);
            if (report.hasBlockingFailure()) {
                log.warn("ALERT nightly validation: setup {} ({} {} {}) has blocking failures {}", r.getId(), r.getExchangeCode(),
                        r.getOpenEnrollmentQuarter(), r.getPlanYear(), report.getBlockingFailures().stream().map(CheckResult::checkId).toList());
            }
        });
        return latest.size();
    }

    /** One rule against one setup without storing anything (rule library test-run). */
    public CheckResult test(Rule rule, SetupRequest setup) {
        return evaluate(rule, context(setup)).check();
    }

    /** A rule's outcome plus what the run store needs. */

    private Evaluated evaluate(Rule rule, RuleContext ctx) {
        var t0 = System.nanoTime();
        try {
            CheckResult check;
            if (rule.kind() == Rule.Kind.SQL) {
                List<Map<String, Object>> rows = readOnlyTx.execute(s -> readOnly.queryForList(rule.sql(), ctx.params()));
                check = result(rule, rows, null, null, null);
            } else if (builtIns.has(rule.ruleId())) {
                var o = builtIns.run(rule.ruleId(), ctx);
                check = result(rule, o.rows(), o.notRun(), o.expected(), o.actual());
            } else {
                check = error(rule, "No built-in implementation for " + rule.ruleId());
            }
            return new Evaluated(rule, check, check.result() == Result.NOT_RUN ? check.fix() : null, ms(t0));
        } catch (DataAccessException | IllegalStateException e) {
            log.warn("Rule {} v{} could not run: {}", rule.ruleId(), rule.version(), e.getMessage());
            var check = error(rule, rootMessage(e));
            return new Evaluated(rule, check, check.fix(), ms(t0));
        }
    }

    private static CheckResult result(Rule rule, List<Map<String, Object>> rows, String notRun, Object expected, Object actual) {
        if (notRun != null) {
            return new CheckResult(rule.ruleId(), rule.severity(), Result.NOT_RUN, rule.title(), notRun, expected, actual, 0, List.of());
        }
        var outcome = rows.isEmpty() ? Result.PASS : switch (rule.severity()) {
            case BLOCKING -> Result.FAIL;
            case WARNING -> Result.WARN;
            case INFO -> Result.INFO;
        };
        var kept = rows.stream().limit(MAX_ROWS).map(ValidationServiceImpl::camelKeys).toList();
        return new CheckResult(rule.ruleId(), rule.severity(), outcome, rule.title(), rule.fix(), expected, actual, rows.size(), kept);
    }

    private static CheckResult error(Rule rule, String message) {
        return new CheckResult(rule.ruleId(), rule.severity(), Result.ERROR, rule.title(), "The rule could not run: " + message,
                null, null, 0, List.of());
    }

    /** The parameters every rule may use (documented in rules.yml). */
    RuleContext context(SetupRequest r) {
        var summary = r.getLoadSummary() == null ? LoadSummary.empty() : r.getLoadSummary();
        var confirmed = r.confirmedGoingAwayPlans();
        var renamed = new TreeSet<>(summary.codesOf(Classification.CONTINUING_RENAMED));
        var cohort = requests.cohortIdOf(r.getOpenEnrollmentQuarter()).orElse(-1L);
        var params = new MapSqlParameterSource()
                .addValue("id", r.getId())
                .addValue("exchange", r.getExchangeCode())
                .addValue("q", r.getOpenEnrollmentQuarter())
                .addValue("prev_q", Exchanges.previous(r.getExchangeCode(), r.getOpenEnrollmentQuarter()).orElse("~"))
                .addValue("other_q", listParam(Exchanges.otherQuartersOf(r.getOpenEnrollmentQuarter())))
                .addValue("cohort", cohort)
                .addValue("s", r.getPlanYearStartDate())
                .addValue("s1", r.dayBeforeStart())
                .addValue("prior_s", r.getPlanYearStartDate().minusYears(1))
                .addValue("pyend", r.getPlanYearEndDate())
                .addValue("confirmed", listParam(confirmed))
                .addValue("renamed", listParam(renamed));
        var payload = SingletonSupplier.of(() -> r.getBplPayloadLocation() == null ? null : snapshots.payload(r.getBplPayloadLocation()));
        return new RuleContext(r, summary, params, confirmed, payload::obtain);
    }

    /** An IN (:list) with no values is invalid SQL; '~' never matches a plan ID. */
    private static List<String> listParam(Collection<String> values) {
        return values.isEmpty() ? List.of("~") : List.copyOf(values);
    }

    private static Map<String, Object> camelKeys(Map<String, Object> row) {
        var out = new LinkedHashMap<String, Object>();
        row.forEach((k, v) -> out.put(ResourceDef.camel(k.toLowerCase()), v instanceof java.sql.Date d ? d.toLocalDate()
                : v instanceof java.sql.Timestamp t ? t.toLocalDateTime() : v));
        return out;
    }

    private static String rootMessage(Throwable e) {
        var t = e;
        while (t.getCause() != null) t = t.getCause();
        var m = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
        return m.length() > 400 ? m.substring(0, 400) + "…" : m;
    }

    private static long ms(long t0) {
        return (System.nanoTime() - t0) / 1_000_000;
    }
}

package com.trinet.hw.bss.datasetup.service.impl;

import com.trinet.hw.bss.datasetup.config.SetupProperties;
import com.trinet.hw.bss.datasetup.dao.PlanDao;
import com.trinet.hw.bss.datasetup.dao.SetupRequestDao;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.event.SetupEvents;
import com.trinet.hw.bss.datasetup.event.SetupEvents.Verb;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import com.trinet.hw.bss.datasetup.model.LoadSummary.Classification;
import com.trinet.hw.bss.datasetup.model.RequestStatus;
import com.trinet.hw.bss.datasetup.model.Rule.Trigger;
import com.trinet.hw.bss.datasetup.model.Stage;
import com.trinet.hw.bss.datasetup.service.ActivationService;
import com.trinet.hw.bss.datasetup.service.AuditService;
import com.trinet.hw.bss.datasetup.service.FingerprintService;
import com.trinet.hw.bss.datasetup.service.ValidationService;
import com.trinet.hw.bss.datasetup.util.EffectiveDates;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Phase 06 (Sequence 2, FR-28..31). Activation is ONE transaction: plans of the setup become visible through the
 * active view (activated_at), confirmed going-away plans end on S − 1 and renamed plans take their new names.
 * Reconciliation runs after commit; then the setup is COMPLETED. Any activation failure rolls back and is E4.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ActivationServiceImpl implements ActivationService {

    private final SetupRequestDao requests;
    private final FingerprintService fingerprints;
    private final ValidationService engine;
    private final PlanDao plans;
    private final AuditService audit;
    private final SetupEvents events;
    private final SetupProperties props;
    private final TransactionTemplate tx;
    private final Clock clock;

    /** Activates the oldest ACTIVATING setup. Called by the scheduler under the run lock. */
    public Optional<Long> activateNext() {
        var next = requests.findOldest(RequestStatus.ACTIVATING);
        if (next.isEmpty()) return Optional.empty();
        var id = next.get().getId();
        try {
            if (next.get().getActivatedAt() == null) {
                activate(id);
            }
            complete(id);
        } catch (RuntimeException e) {
            log.error("Setup {} activation failed", id, e);
            fail(id, e.getMessage());
        }
        return Optional.of(id);
    }

    private void activate(Long id) {
        var payload = tx.execute(s -> {
            var r = requests.findById(id).orElseThrow();
            if (!fingerprints.of(r).equals(r.getApprovedFingerprint())) {
                throw new IllegalStateException("The setup changed after approval (FR-29); an Admin must retry to re-validate");
            }
            var quarter = r.getOpenEnrollmentQuarter();
            var ended = r.confirmedGoingAwayPlans();
            ended.forEach(code -> {
                if (!plans.endPlan(code, quarter, r.dayBeforeStart())) {
                    throw new IllegalStateException("Going-away plan " + code + " is no longer open-ended");
                }
                audit.record(id, "offering_benefit_plan", code + "|" + quarter, AuditAction.UPDATE,
                        Map.of("endDate", EffectiveDates.OPEN_END), Map.of("endDate", r.dayBeforeStart()));
            });
            var renamed = r.getLoadSummary().codesOf(Classification.CONTINUING_RENAMED);
            renamed.forEach(code -> plans.applyNameFrom(code, quarter, r.getPlanYearStartDate()));
            r.setActivatedAt(LocalDateTime.now(clock));
            audit.record(id, "setup_request", id, AuditAction.UPDATE, null, Map.of("activatedAt", r.getActivatedAt()));
            return eventPayload(r, Map.of("plansActivated", plans.plansOfSetup(id).size(), "plansEnded", ended.size(),
                    "plansRenamed", renamed.size()));
        });
        events.publish(Verb.Activated, payload);
        log.info("Setup {} activated", id);
    }

    private void complete(Long id) {
        var payload = tx.execute(s -> {
            var r = requests.findById(id).orElseThrow();
            var report = engine.run(r, Stage.P06, Trigger.ACTIVATION, null, true);
            r.setReconciliationReport(report);
            r.setCompletedAt(LocalDateTime.now(clock));
            audit.record(id, "setup_request", id, AuditAction.STATUS, Map.of("status", r.getStatus()), Map.of("status", RequestStatus.COMPLETED));
            r.setStatus(RequestStatus.COMPLETED);
            if (report.hasBlockingFailure()) {
                log.warn("Setup {} completed with reconciliation failures {}", id,
                        report.getBlockingFailures().stream().map(c -> c.checkId()).toList());
            }
            return eventPayload(r, Map.of("reconciliationPassed", !report.hasBlockingFailure()));
        });
        events.publish(Verb.Completed, payload);
    }

    private void fail(Long id, String cause) {
        tx.executeWithoutResult(s -> {
            var r = requests.findById(id).orElseThrow();
            r.setFailureCause("Activation failed: " + cause);
            audit.record(id, "setup_request", id, AuditAction.STATUS, Map.of("status", r.getStatus()), Map.of("status", RequestStatus.FAILED));
            r.setStatus(RequestStatus.FAILED);
        });
        events.publish(Verb.Failed, Map.of("setupRequestId", id, "exception", "E4", "cause", String.valueOf(cause)));
    }

    /**
     * A load that crashed mid-way leaves the setup IN_PROGRESS (its transaction rolled back, so no data). After the
     * stale threshold it is marked FAILED (E1) so an Admin can retry.
     */
    public int failStaleLoads() {
        var before = LocalDateTime.now(clock).minus(props.scheduler().staleThreshold());
        var stale = requests.findNotUpdatedSince(RequestStatus.IN_PROGRESS, before);
        stale.forEach(r -> {
            tx.executeWithoutResult(s -> {
                var setup = requests.findById(r.getId()).orElseThrow();
                setup.setFailureCause("Load did not finish within " + props.scheduler().staleThreshold());
                audit.record(setup.getId(), "setup_request", setup.getId(), AuditAction.STATUS,
                        Map.of("status", setup.getStatus()), Map.of("status", RequestStatus.FAILED));
                setup.setStatus(RequestStatus.FAILED);
            });
            events.publish(Verb.Failed, Map.of("setupRequestId", r.getId(), "exception", "E1", "cause", "stale load"));
        });
        return stale.size();
    }

    private static Map<String, Object> eventPayload(SetupRequest r, Map<String, Object> extra) {
        var payload = new LinkedHashMap<String, Object>();
        payload.put("setupRequestId", r.getId());
        payload.put("exchange", r.getExchangeCode());
        payload.put("openEnrollmentQuarter", r.getOpenEnrollmentQuarter());
        payload.put("planYear", r.getPlanYear());
        payload.put("planYearStartDate", r.getPlanYearStartDate().toString());
        payload.putAll(extra);
        return payload;
    }
}

package com.trinet.hw.bss.datasetup.service.impl;

import com.trinet.hw.bss.datasetup.client.BplClient;
import com.trinet.hw.bss.datasetup.client.BplClient.BplException;
import com.trinet.hw.bss.datasetup.client.SnapshotStore;
import com.trinet.hw.bss.datasetup.dao.PlanDao;
import com.trinet.hw.bss.datasetup.dao.SetupRequestDao;
import com.trinet.hw.bss.datasetup.dto.CancelReport;
import com.trinet.hw.bss.datasetup.dto.PlanRow;
import com.trinet.hw.bss.datasetup.dto.PlanView;
import com.trinet.hw.bss.datasetup.dto.Preview;
import com.trinet.hw.bss.datasetup.dto.RenamedPlan;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.exception.ErrorCode;
import com.trinet.hw.bss.datasetup.helper.ConfigResources;
import com.trinet.hw.bss.datasetup.helper.ResourceDef;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import com.trinet.hw.bss.datasetup.model.CheckResult;
import com.trinet.hw.bss.datasetup.model.LoadSummary;
import com.trinet.hw.bss.datasetup.model.LoadSummary.Classification;
import com.trinet.hw.bss.datasetup.model.Phase;
import com.trinet.hw.bss.datasetup.model.PlanStatus;
import com.trinet.hw.bss.datasetup.model.Report;
import com.trinet.hw.bss.datasetup.model.RequestStatus;
import com.trinet.hw.bss.datasetup.model.Rule.Trigger;
import com.trinet.hw.bss.datasetup.model.Stage;
import com.trinet.hw.bss.datasetup.security.Actor;
import com.trinet.hw.bss.datasetup.service.AuditService;
import com.trinet.hw.bss.datasetup.service.FingerprintService;
import com.trinet.hw.bss.datasetup.service.LoadService;
import com.trinet.hw.bss.datasetup.service.ValidationService;
import com.trinet.hw.bss.datasetup.service.WorkflowService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The setup state machine (TDD 8.1.2): phase exits with their checks, review (return / approve) and the
 * exception paths (retry, cancel, re-pull). Every transition is audited.
 */
@Service
@RequiredArgsConstructor
public class WorkflowServiceImpl implements WorkflowService {

    /** Tables a setup may change outside its own plans — listed on the preview and on the cancel report. */
    public static final List<String> CONFIGURATION_TABLES = Stream.concat(
                    Stream.of("benefit_type", "offering_carrier", "offering_carrier_name", "offering_carrier_availability"),
                    ConfigResources.ALL.stream().map(ResourceDef::table))
            .toList();

    private static final Set<RequestStatus> EDITABLE = EnumSet.of(RequestStatus.MAPPING, RequestStatus.CONFIGURING, RequestStatus.RETURNED);
    private static final Set<RequestStatus> LOCKED = EnumSet.of(RequestStatus.AWAITING_APPROVAL, RequestStatus.ACTIVATING);
    private static final Set<Phase> USER_PHASES = EnumSet.of(Phase.P02, Phase.P03, Phase.P04);

    private final SetupRequestDao requests;
    private final ValidationService engine;
    private final FingerprintService fingerprints;
    private final PlanDao plans;
    private final BplClient bpl;
    private final LoadService loads;
    private final AuditService audit;
    private final TransactionTemplate tx;
    private final Clock clock;

    // ---------- guards used by every editing API ----------

    public SetupRequest get(Long id) {
        return requests.findById(id).orElseThrow(() -> ApiException.notFound("Setup " + id));
    }

    /**
     * FR-22 / FR-23 — data of {@code phase} may change while the setup is being worked on and that phase is started;
     * earlier phases stay editable until review. Locked (423) while awaiting approval or activating.
     */
    public SetupRequest requireEditable(Long id, Phase phase) {
        var r = get(id);
        if (LOCKED.contains(r.getStatus())) {
            throw new ApiException(ErrorCode.EDITS_LOCKED, "Setup %d is %s; return it to change data".formatted(id, r.getStatus()));
        }
        if (!EDITABLE.contains(r.getStatus())) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "Setup %d cannot be changed while %s".formatted(id, r.getStatus()));
        }
        if (r.getCurrentPhase().compareTo(phase) < 0) {
            throw new ApiException(ErrorCode.PHASE_OUT_OF_ORDER, "Phase %s is not started; complete %s first".formatted(phase, r.getCurrentPhase()));
        }
        return r;
    }

    // ---------- phases (FR-21..24) ----------

    /** Runs the exit checks without changing anything (the "Check" button). */
    @Transactional(readOnly = true)
    public Report check(Long id, Phase phase) {
        var r = get(id);
        return engine.run(r, Stage.of(phase), Trigger.MANUAL, null, false);
    }

    /**
     * Completes the current phase. Blocking failures keep the phase open (422 with the failed checks, E2).
     * Completing P04 also runs full validation; the report is kept on the setup either way.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public SetupRequest completePhase(Long id, Phase phase) {
        if (!USER_PHASES.contains(phase)) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "Phase " + phase + " is completed by the system");
        }
        var r = requireEditable(id, phase);
        if (r.getCurrentPhase() != phase) {
            throw new ApiException(ErrorCode.PHASE_OUT_OF_ORDER, "The current phase is " + r.getCurrentPhase());
        }
        requireNoBlocking(engine.run(r, Stage.of(phase), Trigger.PHASE, null, true), phase);
        if (phase == Phase.P04) {
            var report = engine.run(r, Stage.P05, Trigger.FULL, null, true);
            r.setValidationReport(report);
            requireNoBlocking(report, Phase.P05);
        }
        var next = Phase.values()[phase.ordinal() + 1];
        audit.record(id, "setup_request", id, AuditAction.PHASE, Map.of("phase", phase), Map.of("phase", next, "completed", phase));
        r.setCurrentPhase(next);
        r.setReturnedToPhase(null);
        r.setReturnReason(null);
        changeStatus(r, switch (next) {
            case P03 -> RequestStatus.MAPPING;
            case P04 -> RequestStatus.CONFIGURING;
            default -> RequestStatus.AWAITING_APPROVAL;
        });
        return r;
    }

    @Transactional(readOnly = true)
    public Preview preview(Long id) {
        var r = get(id);
        var summary = r.getLoadSummary() == null ? LoadSummary.empty() : r.getLoadSummary();
        var quarter = r.getOpenEnrollmentQuarter();
        var current = plans.plans(quarter, summary.renamedTo().keySet()).stream()
                .collect(Collectors.toMap(PlanRow::code, PlanRow::name));
        var renamed = summary.renamedTo().entrySet().stream()
                .map(e -> new RenamedPlan(e.getKey(), current.get(e.getKey()), e.getValue())).toList();
        var report = r.getValidationReport() != null ? r.getValidationReport() : engine.run(r, Stage.P05, Trigger.MANUAL, null, false);
        var comparisons = report.checks().stream().filter(c -> c.checkId().startsWith("CMP-")).toList();
        var warnings = report.checks().stream().filter(c -> c.result() == CheckResult.Result.WARN).toList();
        var share = report.checks().stream().filter(c -> c.checkId().equals("PLN-06")).findFirst().orElse(null);
        var newPlanStatus = r.getActivatedAt() == null ? PlanStatus.PENDING : PlanStatus.ACTIVE;
        var newPlans = plans.plansOfSetup(id).stream().map(p -> PlanView.of(p, newPlanStatus)).toList();
        return new Preview(summary.getCounts(), newPlans, summary.codesOf(Classification.CONTINUING), renamed,
                r.getGoingAwayPlans(), audit.changesOf(id, CONFIGURATION_TABLES), comparisons, warnings, share, report);
    }

    @Override
    @Transactional(readOnly = true)
    public Report validationReport(Long id) {
        return Optional.ofNullable(get(id).getValidationReport())
                .orElseThrow(() -> ApiException.notFound("Validation report of setup " + id));
    }

    @Override
    @Transactional(readOnly = true)
    public Report reconciliationReport(Long id) {
        return Optional.ofNullable(get(id).getReconciliationReport())
                .orElseThrow(() -> ApiException.notFound("Reconciliation report of setup " + id));
    }

    // ---------- review (FR-26, FR-27) ----------

    @Transactional
    public SetupRequest returnTo(Long id, Phase target, String reason) {
        var r = get(id);
        requireStatus(r, RequestStatus.AWAITING_APPROVAL);
        if (!USER_PHASES.contains(target)) {
            throw ApiException.field("phase", "A setup can be returned to Phase 02, 03 or 04");
        }
        requireReason(reason);
        r.setCurrentPhase(target);
        r.setReturnedToPhase(target);
        r.setReturnReason(reason);
        audit.record(id, "setup_request", id, AuditAction.PHASE, Map.of("phase", Phase.P05), Map.of("phase", target, "reason", reason));
        changeStatus(r, RequestStatus.RETURNED);
        return r;
    }

    /**
     * BR-10 approver is not the creator; FR-26 BPL must be unchanged since the pull (read outside the transaction).
     * Moves to ACTIVATING with the approved fingerprint; the scheduler activates (202).
     */
    public SetupRequest approve(Long id) {
        var r = get(id);
        requireStatus(r, RequestStatus.AWAITING_APPROVAL);
        var actor = Actor.current();
        if (actor.id().equalsIgnoreCase(r.getCreatedBy())) {
            throw new ApiException(ErrorCode.APPROVER_IS_CREATOR, "Setup %d was created by %s; another reviewer must approve it".formatted(id, r.getCreatedBy()));
        }
        String sha;
        try {
            sha = SnapshotStore.sha256(bpl.fetch(r.getExchangeCode(), r.getOpenEnrollmentQuarter()).raw());
        } catch (BplException e) {
            throw new ApiException(ErrorCode.BPL_UNAVAILABLE, e.getMessage());
        }
        if (!sha.equals(r.getBplPayloadSha256())) {
            throw new ApiException(ErrorCode.BPL_CHANGED, "BPL data changed after the pull on %s; an Admin must re-pull".formatted(r.getBplPulledAt()));
        }
        return tx.execute(s -> {
            var setup = get(id);
            requireStatus(setup, RequestStatus.AWAITING_APPROVAL);
            setup.setApprovedBy(actor.id());
            setup.setApprovedAt(LocalDateTime.now(clock));
            setup.setApprovedFingerprint(fingerprints.of(setup));
            setup.setCurrentPhase(Phase.P06);
            audit.record(id, "setup_request", id, AuditAction.PHASE, Map.of("phase", Phase.P05),
                    Map.of("phase", Phase.P06, "approvedBy", actor.id(), "fingerprint", setup.getApprovedFingerprint()));
            changeStatus(setup, RequestStatus.ACTIVATING);
            return setup;
        });
    }

    // ---------- exceptions (FR-32..34) ----------

    /**
     * E1 (load failed): remove anything tagged to the setup and queue a fresh load. E4 (activation failed): queue
     * activation again — unless the data changed after approval, in which case approval is withdrawn and the
     * setup goes back for validation and a new approval.
     */
    @Transactional
    public SetupRequest retry(Long id) {
        var r = get(id);
        requireStatus(r, RequestStatus.FAILED);
        r.setFailureCause(null);
        if (r.getActivatedAt() != null) {
            // activated but reconciliation did not finish: resume it
            changeStatus(r, RequestStatus.ACTIVATING);
            return r;
        }
        if (r.failedDuringActivation()) {
            if (fingerprints.of(r).equals(r.getApprovedFingerprint())) {
                changeStatus(r, RequestStatus.ACTIVATING);
                return r;
            }
            r.setApprovedBy(null);
            r.setApprovedAt(null);
            r.setApprovedFingerprint(null);
            var report = engine.run(r, Stage.P05, Trigger.FULL, null, true);
            r.setValidationReport(report);
            if (report.hasBlockingFailure()) {
                r.setCurrentPhase(Phase.P04);
                r.setReturnedToPhase(Phase.P04);
                r.setReturnReason("Data changed after approval and validation now fails");
                changeStatus(r, RequestStatus.RETURNED);
            } else {
                r.setCurrentPhase(Phase.P05);
                changeStatus(r, RequestStatus.AWAITING_APPROVAL);
            }
            return r;
        }
        removeSetupData(r);
        r.setLoadSummary(null);
        r.setGoingAwayPlans(new ArrayList<>());
        r.setValidationReport(null);
        r.setAttemptNo(r.getAttemptNo() + 1);
        r.setCurrentPhase(Phase.P01);
        changeStatus(r, RequestStatus.PENDING);
        return r;
    }

    /** FR-33 — before activation only. Plans of the setup are removed; configuration is listed for manual review. */
    @Transactional
    public SetupRequest cancel(Long id, String reason) {
        requireReason(reason);
        var r = get(id);
        if (r.getActivatedAt() != null || EnumSet.of(RequestStatus.IN_PROGRESS, RequestStatus.ACTIVATING, RequestStatus.COMPLETED,
                RequestStatus.CANCELLED).contains(r.getStatus())) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "Setup %d cannot be cancelled while %s".formatted(id, r.getStatus()));
        }
        removeSetupData(r);
        audit.record(id, "setup_request", id, AuditAction.STATUS, Map.of("status", r.getStatus()),
                Map.of("status", RequestStatus.CANCELLED, "reason", reason));
        r.setStatus(RequestStatus.CANCELLED);
        return r;
    }

    @Transactional(readOnly = true)
    public CancelReport cancelReport(Long id) {
        var r = get(id);
        requireStatus(r, RequestStatus.CANCELLED);
        var reason = audit.phaseHistory(id).stream()
                .filter(e -> e.newValue() != null && "CANCELLED".equals(e.newValue().path("status").asText()))
                .reduce((a, b) -> b)
                .map(e -> e.newValue().path("reason").asText(null))
                .orElse(null);
        return new CancelReport(id, reason, r.getUpdatedBy(), r.getUpdatedAt(), audit.changesOf(id, CONFIGURATION_TABLES));
    }

    public SetupRequest rePull(Long id) {
        return loads.rePull(id);
    }

    /** An Admin closes a load issue after resolving it with BPL (OI-25 returning plan, missing associated plan). */
    @Transactional
    public SetupRequest resolveIssue(Long id, String code, String planCode, String reason) {
        requireReason(reason);
        var r = requireEditable(id, Phase.P02);
        var summary = r.getLoadSummary().copy();
        if (!summary.issues().removeIf(i -> i.code().equals(code) && i.planCode().equals(planCode))) {
            throw ApiException.notFound("Issue %s for plan %s".formatted(code, planCode));
        }
        r.setLoadSummary(summary);
        audit.record(id, "setup_request", id, AuditAction.UPDATE, Map.of("issue", code, "planCode", planCode), Map.of("resolved", reason));
        return r;
    }

    // ---------- helpers ----------

    /** Plans tagged to the setup (with names, regions, base mappings) and the renamed-plan name rows from S. */
    private void removeSetupData(SetupRequest r) {
        var quarter = r.getOpenEnrollmentQuarter();
        var start = r.getPlanYearStartDate();
        var codes = plans.plansOfSetup(r.getId()).stream().map(PlanRow::code).toList();
        plans.deleteSetupPlans(r.getId(), quarter, start, codes);
        if (r.getLoadSummary() != null) {
            r.getLoadSummary().renamedTo().keySet().forEach(code -> plans.deleteNameFrom(code, quarter, start));
        }
        codes.forEach(c -> audit.record(r.getId(), "offering_benefit_plan", c + "|" + quarter, AuditAction.DELETE, Map.of("planCode", c), null));
    }

    private static void requireNoBlocking(Report report, Phase phase) {
        if (report.hasBlockingFailure()) {
            throw new ApiException(ErrorCode.EXIT_CHECKS_FAILED, "Phase %s has %d blocking check failure(s)".formatted(phase, report.getBlockingFailures().size()))
                    .with("checks", report.getBlockingFailures());
        }
    }

    private static void requireStatus(SetupRequest r, RequestStatus expected) {
        if (r.getStatus() != expected) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "Setup %d is %s, expected %s".formatted(r.getId(), r.getStatus(), expected));
        }
    }

    private static void requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ApiException(ErrorCode.REASON_REQUIRED, "A reason is required");
        }
    }

    private void changeStatus(SetupRequest r, RequestStatus to) {
        audit.record(r.getId(), "setup_request", r.getId(), AuditAction.STATUS, Map.of("status", r.getStatus()), Map.of("status", to));
        r.setStatus(to);
    }
}

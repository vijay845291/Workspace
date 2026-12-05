package com.trinet.hw.bss.datasetup.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.trinet.hw.bss.datasetup.dao.BplSnapshotDao;
import com.trinet.hw.bss.datasetup.dao.PlanDao;
import com.trinet.hw.bss.datasetup.dao.RenewalWindowDao;
import com.trinet.hw.bss.datasetup.dao.SetupRequestDao;
import com.trinet.hw.bss.datasetup.dto.AuditEntry;
import com.trinet.hw.bss.datasetup.dto.CreateRequest;
import com.trinet.hw.bss.datasetup.dto.SetupView;
import com.trinet.hw.bss.datasetup.dto.TransitionRequest;
import com.trinet.hw.bss.datasetup.dto.setup.LoadSummaryView;
import com.trinet.hw.bss.datasetup.dto.setup.PhaseChange;
import com.trinet.hw.bss.datasetup.entity.RenewalWindow;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.exception.ErrorCode;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import com.trinet.hw.bss.datasetup.model.BplPull;
import com.trinet.hw.bss.datasetup.model.LoadSummary;
import com.trinet.hw.bss.datasetup.model.LoadSummary.Classification;
import com.trinet.hw.bss.datasetup.model.LoadSummary.Issue;
import com.trinet.hw.bss.datasetup.model.Phase;
import com.trinet.hw.bss.datasetup.model.RequestStatus;
import com.trinet.hw.bss.datasetup.model.WorkflowEvent;
import com.trinet.hw.bss.datasetup.model.WorkflowEvent.Field;
import com.trinet.hw.bss.datasetup.security.Actor;
import com.trinet.hw.bss.datasetup.service.AuditService;
import com.trinet.hw.bss.datasetup.service.SetupRequestService;
import com.trinet.hw.bss.datasetup.service.WorkflowService;
import com.trinet.hw.bss.datasetup.util.Exchanges;
import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SetupRequestServiceImpl implements SetupRequestService {

    private static final Set<Phase> USER_PHASES = EnumSet.of(Phase.P02, Phase.P03, Phase.P04);

    private final SetupRequestDao requests;
    private final RenewalWindowDao windows;
    private final WorkflowService workflow;
    private final AuditService audit;
    private final PlanDao plans;
    private final BplSnapshotDao snapshots;
    private final Clock clock;

    @Override
    @Transactional
    public SetupView create(CreateRequest req) {
        Exchanges.requireValid(req.exchange(), req.quarter());
        if (req.planYearStart().getYear() != req.planYear()) {
            throw ApiException.field("planYearStart", "Plan year start must be in plan year " + req.planYear());
        }
        var window = requireOpenWindow(req);
        requests.findInScope(
                        req.exchange(), req.quarter(), req.planYear(), RequestStatus.CANCELLED)
                .ifPresent(existing -> {
                    throw new ApiException(ErrorCode.SCOPE_ALREADY_OPEN, "Setup %d for %s %s %d is %s".formatted(
                            existing.getId(), req.exchange(), req.quarter(), req.planYear(), existing.getStatus()));
                });

        var r = new SetupRequest();
        r.setExchangeCode(req.exchange());
        r.setOpenEnrollmentQuarter(req.quarter());
        r.setPlanYear(req.planYear());
        r.setPlanYearStartDate(req.planYearStart());
        r.setPlanYearEndDate(requests.cohortPlanYearEnd(req.quarter(), req.planYearStart())
                .orElse(req.planYearStart().plusYears(1).minusDays(1)));
        requests.create(r);
        audit.record(r.getId(), "setup_request", r.getId(), AuditAction.CREATE, null, SetupView.of(r, null));
        return SetupView.of(r, null);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SetupView> search(String exchange, String quarter, Integer planYear, RequestStatus status, Pageable pageable) {
        var page = requests.search(exchange, quarter, planYear, status, pageable);
        var pulledAt = snapshots.latestPulledAt(page.getContent().stream().map(SetupRequest::getId).toList());
        return page.map(r -> SetupView.of(r, pulledAt.get(r.getId())));
    }

    @Override
    @Transactional(readOnly = true)
    public SetupView get(Long id) {
        return view(require(id));
    }

    @Override
    @Transactional(readOnly = true)
    public LoadSummaryView loadSummary(Long id) {
        var r = require(id);
        var summary = Objects.requireNonNullElseGet(r.getLoadSummary(), LoadSummary::empty);
        var withoutCarrier = (int) plans.plans(r.getOpenEnrollmentQuarter(), summary.codesOf(Classification.NEW)).stream()
                .filter(p -> p.offeringCarrierId() == null).count();
        return new LoadSummaryView(snapshots.latestPull(id).map(BplPull::pulledAt).orElse(null), summary.getCounts(), summary.newBenefitTypes(), summary.unmappedBplCarriers(),
                withoutCarrier, summary.issues().stream().map(i -> new LoadSummaryView.Issue(i.getId(), i.code(), i.planCode(), i.message())).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<PhaseChange> phaseHistory(Long id) {
        require(id);
        return audit.phaseHistory(id).stream().map(SetupRequestServiceImpl::phaseChange).toList();
    }

    /** PHASE entries hold {phase} before and {phase, completed | reason} after; STATUS entries hold {status} before and after. */
    private static PhaseChange phaseChange(AuditEntry e) {
        var type = e.action() == AuditAction.PHASE ? PhaseChange.Type.PHASE : PhaseChange.Type.STATUS;
        var field = type == PhaseChange.Type.PHASE ? "phase" : "status";
        return new PhaseChange(type, text(e.oldValue(), field), text(e.newValue(), field), text(e.newValue(), "reason"),
                e.actor(), e.actorRole(), e.actedAt());
    }

    private static String text(JsonNode node, String field) {
        return node == null || !node.hasNonNull(field) ? null : node.get(field).asText();
    }

    private SetupView view(SetupRequest r) {
        return SetupView.of(r, snapshots.latestPull(r.getId()).map(BplPull::pulledAt).orElse(null));
    }

    @Override
    @Transactional(readOnly = true)
    public SetupRequest require(Long id) {
        return requests.findById(id).orElseThrow(() -> ApiException.notFound("Setup " + id));
    }

    /**
     * Not transactional itself: each workflow operation keeps its own transaction (APPROVE reads BPL outside one,
     * COMPLETE_PHASE keeps the failed checks it stored).
     */
    @Override
    public SetupView transition(Long id, TransitionRequest t) {
        var event = t.event();
        Actor.requirePermission(event.getPermission());
        requireFieldsOf(event, t);
        var setup = switch (event) {
            case COMPLETE_PHASE -> workflow.completePhase(id, t.phase());
            case APPROVE -> workflow.approve(id);
            case RETURN -> workflow.returnTo(id, t.targetPhase(), t.reason());
            case RETRY -> workflow.retry(id);
            case CANCEL -> workflow.cancel(id, t.reason());
            case RE_PULL -> workflow.rePull(id);
            case RESOLVE_ISSUE -> {
                var separator = t.issueId().indexOf(Issue.ID_SEPARATOR);
                if (separator <= 0) throw ApiException.field("issueId", "Use the id of an issue in the load summary");
                yield workflow.resolveIssue(id, t.issueId().substring(0, separator), t.issueId().substring(separator + 1), t.reason());
            }
        };
        return view(setup);
    }

    private static void requireFieldsOf(WorkflowEvent event, TransitionRequest t) {
        var sent = t.sentFields();
        sent.stream().filter(f -> !event.getFields().contains(f)).findFirst().ifPresent(unused -> {
            throw ApiException.field(unused.getJson(), event + " does not use " + unused.getJson());
        });
        if (event.getFields().contains(Field.REASON) && !sent.contains(Field.REASON)) {
            throw new ApiException(ErrorCode.REASON_REQUIRED, event + " needs a reason");
        }
        for (var field : event.getFields()) {
            if (!sent.contains(field)) throw ApiException.field(field.getJson(), event + " needs " + field.getJson());
        }
        var phase = event == WorkflowEvent.COMPLETE_PHASE ? t.phase() : t.targetPhase();
        if (phase != null && !USER_PHASES.contains(phase)) {
            throw ApiException.field(event == WorkflowEvent.COMPLETE_PHASE ? "phase" : "targetPhase", "Use P02, P03 or P04");
        }
    }

    /** FR-01: create only while the window is open (server-side check). */
    private RenewalWindow requireOpenWindow(CreateRequest req) {
        var window = windows.findByScope(req.exchange(), req.quarter(), req.planYear())
                .orElseThrow(() -> new ApiException(ErrorCode.WINDOW_NOT_OPEN,
                        "No renewal window for %s %s %d".formatted(req.exchange(), req.quarter(), req.planYear())));
        return switch (window.stateOn(LocalDate.now(clock))) {
            case OPEN -> window;
            case OPENS_LATER -> throw new ApiException(ErrorCode.WINDOW_NOT_OPEN, "The renewal window opens on " + window.getOpenDate());
            case CLOSED -> throw new ApiException(ErrorCode.WINDOW_NOT_OPEN, "The renewal window closed on " + window.getCloseDate());
        };
    }
}

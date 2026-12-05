package com.trinet.hw.bss.datasetup.service.impl;

import com.trinet.hw.bss.datasetup.client.BplClient;
import com.trinet.hw.bss.datasetup.client.BplClient.BplException;
import com.trinet.hw.bss.datasetup.client.BplPayload;
import com.trinet.hw.bss.datasetup.dao.BenefitTypeDao;
import com.trinet.hw.bss.datasetup.dao.BplSnapshotDao;
import com.trinet.hw.bss.datasetup.dao.CarrierDao;
import com.trinet.hw.bss.datasetup.dao.PlanDao;
import com.trinet.hw.bss.datasetup.dao.SetupRequestDao;
import com.trinet.hw.bss.datasetup.dto.ExistingPlan;
import com.trinet.hw.bss.datasetup.dto.PlanRow;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.event.SetupEvents;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.exception.ErrorCode;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import com.trinet.hw.bss.datasetup.model.BplPull;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry.Source;
import com.trinet.hw.bss.datasetup.model.LoadSummary;
import com.trinet.hw.bss.datasetup.model.LoadSummary.Classification;
import com.trinet.hw.bss.datasetup.model.LoadSummary.Issue;
import com.trinet.hw.bss.datasetup.model.LoadSummary.SuggestionSource;
import com.trinet.hw.bss.datasetup.model.Phase;
import com.trinet.hw.bss.datasetup.model.RequestStatus;
import com.trinet.hw.bss.datasetup.model.Rule.Trigger;
import com.trinet.hw.bss.datasetup.model.Stage;
import com.trinet.hw.bss.datasetup.service.AuditService;
import com.trinet.hw.bss.datasetup.service.LoadService;
import com.trinet.hw.bss.datasetup.service.ValidationService;
import com.trinet.hw.bss.datasetup.service.support.CarrierChanges;
import com.trinet.hw.bss.datasetup.service.support.CarrierSuggester;
import com.trinet.hw.bss.datasetup.service.support.CarrierSuggester.Suggestion;
import com.trinet.hw.bss.datasetup.util.Hashes;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockingTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Phase 01 — pull BPL, validate, snapshot, then load and classify in ONE transaction (Sequence 1, FR-04..06).
 * A failed first load leaves no plan data and sets the setup to FAILED (E1).
 * Re-pull (FR-34) runs the same reconciliation against the setup's previous BPL snapshot so unchanged work is kept.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoadServiceImpl implements LoadService {

    private static final Set<RequestStatus> RE_PULLABLE = EnumSet.of(RequestStatus.MAPPING, RequestStatus.CONFIGURING, RequestStatus.RETURNED);

    private final SetupRequestDao requests;
    private final BplClient bpl;
    private final BplSnapshotDao snapshots;
    private final PlanDao plans;
    private final BenefitTypeDao benefitTypes;
    private final CarrierDao carriers;
    private final CarrierSuggester suggester;
    private final CarrierChanges carrierChanges;
    private final AuditService audit;
    private final SetupEvents events;
    private final TransactionTemplate tx;
    private final LockingTaskExecutor locks;
    private final ValidationService engine;
    private final Clock clock;

    // ---------- scheduled first load ----------

    /** Picks the oldest PENDING setup and loads it. Called by the scheduler under the run lock. */
    public Optional<Long> loadNextPending() {
        var id = tx.execute(s -> requests.findOldest(RequestStatus.PENDING)
                .map(r -> {
                    changeStatus(r, RequestStatus.IN_PROGRESS);
                    return r.getId();
                })
                .orElse(null));
        if (id == null) return Optional.empty();
        load(id);
        return Optional.of(id);
    }

    private void load(Long id) {
        var r = requests.findById(id).orElseThrow();
        try {
            var response = fetchValid(r);
            tx.executeWithoutResult(s -> {
                var setup = requests.findById(id).orElseThrow();
                reconcile(setup, response.payload(), null);
                record(setup, response.raw());
                setup.setCurrentPhase(Phase.P02);
                changeStatus(setup, RequestStatus.MAPPING);
            });
            log.info("Setup {} loaded", id);
            validateIntake(id);
        } catch (BplException e) {
            fail(id, e.getMessage());
        } catch (RuntimeException e) {
            log.error("Setup {} load failed", id, e);
            fail(id, "Load failed: " + e.getMessage());
        }
    }

    // ---------- re-pull (FR-34) ----------

    /** Reads BPL again for an open setup and reconciles. Runs under the scheduler lock so it never overlaps a load or activation. */
    public SetupRequest rePull(Long id) {
        var config = new LockConfiguration(clock.instant(), RUN_LOCK, Duration.ofMinutes(30), Duration.ZERO);
        try {
            var result = locks.executeWithLock(() -> doRePull(id), config);
            if (!result.wasExecuted()) {
                throw new ApiException(ErrorCode.INVALID_TRANSITION, "A load or activation is running — try again in a few minutes");
            }
            return result.getResult();
        } catch (RuntimeException e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    private SetupRequest doRePull(Long id) {
        var r = requests.findById(id).orElseThrow(() -> ApiException.notFound("Setup " + id));
        if (!RE_PULLABLE.contains(r.getStatus())) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "Re-pull is possible before review only; the setup is " + r.getStatus());
        }
        BplClient.Response response;
        try {
            response = fetchValid(r);
        } catch (BplException e) {
            throw new ApiException(ErrorCode.BPL_UNAVAILABLE, e.getMessage());
        }
        if (snapshots.latestPull(id).map(BplPull::sha256).filter(Hashes.sha256(response.raw())::equals).isPresent()) {
            return r;
        }
        var previous = snapshots.latest(id).orElse(null);
        return tx.execute(s -> {
            var setup = requests.findById(id).orElseThrow();
            var before = setup.getLoadSummary().getCounts();
            reconcile(setup, response.payload(), previous);
            var sha256 = record(setup, response.raw());
            if (setup.getCurrentPhase().compareTo(Phase.P03) > 0) {
                setup.setCurrentPhase(Phase.P03);
            }
            audit.record(id, "setup_request", id, AuditAction.UPDATE, Map.of("rePull", before),
                    Map.of("rePull", setup.getLoadSummary().getCounts(), "bplPayloadSha256", sha256));
            if (setup.getStatus() != RequestStatus.MAPPING && setup.getCurrentPhase() == Phase.P03) {
                changeStatus(setup, RequestStatus.MAPPING);
            }
            engine.run(setup, Stage.LOAD, Trigger.LOAD, null, true);
            return setup;
        });
    }

    // ---------- reconciliation shared by load and re-pull ----------

    /**
     * Classifies every BPL plan (BR-05), creates NEW plans, proposes going-away plans (BR-07) and rebuilds the summary.
     * {@code previous} is the payload of the last pull (null on the first load): plans whose BPL data did not change keep
     * the user's work (carrier, corrections, renamed-name override, going-away decisions).
     */
    private void reconcile(SetupRequest r, BplPayload payload, BplPayload previous) {
        var id = r.getId();
        var quarter = r.getOpenEnrollmentQuarter();
        var start = r.getPlanYearStartDate();
        var prev = Optional.ofNullable(r.getLoadSummary()).orElseGet(LoadSummary::empty);
        Map<String, BplPayload.Plan> prevBpl = previous == null ? Map.of()
                : previous.plans().stream().collect(Collectors.toMap(BplPayload.Plan::planId, Function.identity(), (a, b) -> a));

        var added = benefitTypes.addMissing(payload.benefitTypes());
        added.forEach(code -> audit.record(id, "benefit_type", code, AuditAction.CREATE, null, Map.of("benefitTypeCode", code)));
        var typeOf = benefitTypes.resolution();
        var existing = plans.plansInQuarter(quarter);
        Map<String, PlanRow> own = plans.plansOfSetup(id).stream().collect(Collectors.toMap(PlanRow::code, Function.identity()));

        var summary = LoadSummary.empty();
        var newTypes = new TreeSet<>(prev.newBenefitTypes());
        newTypes.addAll(added);
        summary.newBenefitTypes().addAll(newTypes);
        summary.issues().addAll(prev.issues().stream().filter(i -> !LOAD_ISSUES.contains(i.code())).toList());

        var inBpl = payload.plans().stream().map(BplPayload.Plan::planId).collect(Collectors.toSet());
        List<BplPayload.Plan> created = new ArrayList<>();

        for (var p : payload.plans()) {
            var code = p.planId();
            summary.bplCarrierOf().put(code, p.carrierName());
            var mine = own.get(code);
            if (mine != null) {
                if (p.equals(prevBpl.get(code))) {
                    summary.classification().put(code, Classification.NEW);
                    summary.carrierSuggestion().put(code, prev.carrierSuggestion().getOrDefault(code, SuggestionSource.UNRESOLVED));
                } else {
                    // BPL changed this new plan: rebuild it from BPL, keeping a manual carrier that is still allowed
                    plans.deleteSetupPlans(id, quarter, start, List.of(code));
                    var keep = prev.carrierSuggestion().get(code) == SuggestionSource.MANUAL && mine.offeringCarrierId() != null
                            && carriers.idsOf(p.carrierName()).contains(mine.offeringCarrierId())
                            ? new Suggestion(mine.offeringCarrierId(), SuggestionSource.MANUAL) : null;
                    create(r, p, typeOf, keep, summary);
                    created.add(p);
                }
                continue;
            }
            var ex = existing.get(code);
            if (ex == null) {
                create(r, p, typeOf, null, summary);
                created.add(p);
            } else if (!ex.activeOpenEnded()) {
                summary.issues().add(new Issue("RETURNING_PLAN", code, "Plan returns after going away under the same plan ID (OI-25)"));
            } else {
                continuing(r, p, ex, typeOf, prev, prevBpl.get(code), summary);
            }
        }

        // new plans of this setup that BPL no longer sends
        var dropped = own.keySet().stream().filter(c -> !inBpl.contains(c)).toList();
        plans.deleteSetupPlans(id, quarter, start, dropped);
        dropped.forEach(c -> audit.record(id, "offering_benefit_plan", c + "|" + quarter, AuditAction.DELETE, Map.of("reason", "Dropped by BPL"), null));

        // dependent / HSA associations once all new plans exist (FR-LOAD-07)
        for (var p : created) {
            var assoc = p.associatedPlanId();
            if (assoc == null) continue;
            if (inBpl.contains(assoc) || existing.containsKey(assoc)) {
                plans.setAssociatedPlan(p.planId(), quarter, assoc);
            } else {
                summary.issues().add(new Issue("ASSOCIATED_PLAN_MISSING", p.planId(), "Associated plan " + assoc + " is not in BPL or BSS"));
            }
        }

        reportCarrierChanges(existing, summary);
        r.setGoingAwayPlans(goingAway(r, existing, own.keySet(), inBpl, summary));

        var newPlanCarriers = summary.codesOf(Classification.NEW).stream().map(summary.bplCarrierOf()::get).collect(Collectors.toSet());
        var mapped = carriers.idsByBplCarrier(newPlanCarriers).keySet();
        Set<String> unmapped = new TreeSet<>();
        newPlanCarriers.stream().filter(c -> !mapped.contains(c)).forEach(unmapped::add);
        summary.unmappedBplCarriers().addAll(unmapped);
        summary.unresolvedPlans().addAll(summary.carrierSuggestion().entrySet().stream()
                .filter(e -> e.getValue() == SuggestionSource.UNRESOLVED).map(Map.Entry::getKey).toList());
        r.setLoadSummary(summary);
    }

    private static final Set<String> LOAD_ISSUES = Set.of("RETURNING_PLAN", "ASSOCIATED_PLAN_MISSING", "ATTRIBUTE_CHANGED", CarrierChanges.ISSUE);

    /** BR-15, DD-5 a: a continuing plan whose BPL carrier changed keeps its offering carrier; the load reports it (BPL-05). */
    private void reportCarrierChanges(Map<String, ExistingPlan> existing, LoadSummary summary) {
        var offeringCarrierOf = new HashMap<String, Long>();
        summary.classification().forEach((code, cls) -> {
            var carrierId = existing.get(code) == null ? null : existing.get(code).offeringCarrierId();
            if (CarrierChanges.appliesTo(cls) && carrierId != null) offeringCarrierOf.put(code, carrierId);
        });
        new TreeMap<>(carrierChanges.previousBplCarriers(summary.bplCarrierOf(), offeringCarrierOf)).forEach((code, previous) -> summary.issues()
                .add(new Issue(CarrierChanges.ISSUE, code, CarrierChanges.message(previous, summary.bplCarrierOf().get(code)))));
    }

    private void create(SetupRequest r, BplPayload.Plan p, Map<String, String> typeOf, Suggestion keep, LoadSummary summary) {
        var benefitType = typeOf.getOrDefault(p.benefitTypeCode(), p.benefitTypeCode());
        var s = keep != null ? keep
                : suggester.suggest(benefitType, p.planName(), p.carrierName(), p.situs(), r.getOpenEnrollmentQuarter(), r.getPlanYearStartDate());
        plans.createNewPlan(p, r.getOpenEnrollmentQuarter(), r.getPlanYearStartDate(), r.getId(), benefitType, s.carrierId());
        audit.record(r.getId(), "offering_benefit_plan", p.planId() + "|" + r.getOpenEnrollmentQuarter(), AuditAction.CREATE, null,
                Map.of("name", p.planName(), "carrierSuggestion", s.source()));
        summary.classification().put(p.planId(), Classification.NEW);
        summary.carrierSuggestion().put(p.planId(), s.source());
    }

    /** Same plan ID already active in the quarter: same name → CONTINUING, new name → CONTINUING_RENAMED (name row from S). */
    private void continuing(SetupRequest r, BplPayload.Plan p, ExistingPlan ex, Map<String, String> typeOf,
                            LoadSummary prev, BplPayload.Plan prevPlan, LoadSummary summary) {
        var code = p.planId();
        var quarter = r.getOpenEnrollmentQuarter();
        var start = r.getPlanYearStartDate();
        var bplType = typeOf.getOrDefault(p.benefitTypeCode(), p.benefitTypeCode());
        var changes = new ArrayList<String>();
        addIfChanged(changes, "benefit type", ex.benefitTypeCode(), bplType);
        addIfChanged(changes, "situs", ex.situs(), p.situs());
        addIfChanged(changes, "category", ex.planCategoryCode(), p.planCategoryCode());
        if (!changes.isEmpty()) {
            summary.issues().add(new Issue("ATTRIBUTE_CHANGED", code, "BPL changed attributes other than the name (OI-19): " + String.join(", ", changes)));
        }
        if (ex.name().equals(p.planName())) {
            summary.classification().put(code, Classification.CONTINUING);
            if (prev.renamedTo().containsKey(code)) plans.deleteNameFrom(code, quarter, start);
            return;
        }
        var unchangedInBpl = prevPlan != null && prevPlan.planName().equals(p.planName());
        var name = unchangedInBpl && prev.renamedTo().containsKey(code) ? prev.renamedTo().get(code) : p.planName();
        plans.setNameFrom(code, quarter, start, name);
        summary.classification().put(code, Classification.CONTINUING_RENAMED);
        summary.renamedTo().put(code, name);
    }

    private static void addIfChanged(List<String> changes, String attribute, String before, String after) {
        if (!Objects.equals(before, after)) changes.add("%s %s→%s".formatted(attribute, before, after));
    }

    /** BR-07 — proposals for active plans BPL no longer sends; decisions and manual entries survive a re-pull. */
    private List<GoingAwayEntry> goingAway(SetupRequest r, Map<String, ExistingPlan> existing, Set<String> own,
                                           Set<String> inBpl, LoadSummary summary) {
        Map<String, GoingAwayEntry> before = r.getGoingAwayPlans().stream()
                .collect(Collectors.toMap(GoingAwayEntry::planCode, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        var result = new ArrayList<GoingAwayEntry>();
        var seen = new HashSet<String>();
        existing.values().stream()
                .filter(ExistingPlan::activeOpenEnded)
                .filter(ex -> !own.contains(ex.code()) && !inBpl.contains(ex.code()))
                .forEach(ex -> {
                    var old = before.get(ex.code());
                    result.add(old == null ? GoingAwayEntry.proposed(ex.code())
                            : new GoingAwayEntry(ex.code(), Source.MISSING_FROM_BPL, old.decision(), old.reason(), old.decidedBy(), old.decidedAt()));
                    seen.add(ex.code());
                });
        before.values().stream()
                .filter(e -> e.source() == Source.MANUAL && !seen.contains(e.planCode()))
                .filter(e -> Optional.ofNullable(existing.get(e.planCode())).map(ExistingPlan::activeOpenEnded).orElse(false))
                .forEach(result::add);
        result.forEach(e -> summary.classification().put(e.planCode(), Classification.GOING_AWAY));
        return result;
    }

    // ---------- helpers ----------

    private BplClient.Response fetchValid(SetupRequest r) {
        var response = bpl.fetch(r.getExchangeCode(), r.getOpenEnrollmentQuarter());
        var problems = response.payload().problems(r.getExchangeCode(), r.getOpenEnrollmentQuarter());
        if (!problems.isEmpty()) {
            throw new BplException("BPL response failed validation: " + String.join("; ", problems.subList(0, Math.min(5, problems.size()))));
        }
        return response;
    }

    /** Stores the BPL response in the same transaction as the load, so a rolled-back load leaves no snapshot (D-39). */
    private String record(SetupRequest r, byte[] rawPayload) {
        return snapshots.save(r.getId(), rawPayload, LocalDateTime.now(clock));
    }

    /** FR-40 — BPL rules and the first plan comparison run right after intake; the result is kept, nothing is blocked. */
    private void validateIntake(Long id) {
        try {
            tx.executeWithoutResult(s -> engine.run(requests.findById(id).orElseThrow(), Stage.LOAD, Trigger.LOAD, null, true));
        } catch (RuntimeException e) {
            log.error("Setup {} intake validation could not run", id, e);
        }
    }

    private void fail(Long id, String cause) {
        tx.executeWithoutResult(s -> {
            var r = requests.findById(id).orElseThrow();
            r.setStatusReason(cause);
            changeStatus(r, RequestStatus.FAILED);
        });
        events.publish(SetupEvents.Verb.Failed, Map.of("setupRequestId", id, "exception", "E1", "cause", cause));
        log.warn("Setup {} failed (E1): {}", id, cause);
    }

    private void changeStatus(SetupRequest r, RequestStatus to) {
        audit.record(r.getId(), "setup_request", r.getId(), AuditAction.STATUS, Map.of("status", r.getStatus()), Map.of("status", to));
        r.setStatus(to);
    }
}

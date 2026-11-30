package com.trinet.hw.bss.datasetup.service.impl;

import com.trinet.hw.bss.datasetup.dao.BenefitTypeDao;
import com.trinet.hw.bss.datasetup.dao.CarrierDao;
import com.trinet.hw.bss.datasetup.dao.PlanDao;
import com.trinet.hw.bss.datasetup.dto.BaseMapping;
import com.trinet.hw.bss.datasetup.dto.CarrierRef;
import com.trinet.hw.bss.datasetup.dto.NameRow;
import com.trinet.hw.bss.datasetup.dto.PlanRegion;
import com.trinet.hw.bss.datasetup.dto.PlanRow;
import com.trinet.hw.bss.datasetup.dto.PlanView;
import com.trinet.hw.bss.datasetup.dto.common.BenefitTypeRef;
import com.trinet.hw.bss.datasetup.dto.plan.ContinuingPlanView;
import com.trinet.hw.bss.datasetup.dto.plan.GoingAwayPlanView;
import com.trinet.hw.bss.datasetup.dto.plan.NewPlanView;
import com.trinet.hw.bss.datasetup.dto.plan.OfferedPlanView;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingSummary;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.model.BenefitType;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry.Decision;
import com.trinet.hw.bss.datasetup.model.Include;
import com.trinet.hw.bss.datasetup.model.LoadSummary;
import com.trinet.hw.bss.datasetup.model.LoadSummary.Classification;
import com.trinet.hw.bss.datasetup.model.PlanStatus;
import com.trinet.hw.bss.datasetup.service.LiveOfferingService;
import com.trinet.hw.bss.datasetup.service.PlanQueryService;
import com.trinet.hw.bss.datasetup.service.SetupRequestService;
import com.trinet.hw.bss.datasetup.service.support.CarrierChanges;
import com.trinet.hw.bss.datasetup.util.EffectiveDates;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PlanQueryServiceImpl implements PlanQueryService {

    /** Sort properties of every plan list, in memory (setup lists) and in SQL (live and active plans). */
    private static final Map<String, Comparator<PlanView>> SORTABLE = Map.of(
            "code", Comparator.comparing(PlanView::code),
            "name", Comparator.comparing(PlanView::name, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));

    /** What every list of a setup's or a quarter's plans shows with each plan. */
    private static final Set<Include.Plan> LIST = EnumSet.of(Include.Plan.CARRIER, Include.Plan.REGIONS, Include.Plan.BASE_MAPPING);
    private static final Set<Include.Plan> CARRIER_ONLY = EnumSet.of(Include.Plan.CARRIER);

    private final SetupRequestService setups;
    private final LiveOfferingService offerings;
    private final PlanDao plans;
    private final CarrierDao carriers;
    private final BenefitTypeDao benefitTypes;
    private final CarrierChanges carrierChanges;
    private final Clock clock;

    // ---------- Phase 03 ----------

    @Override
    @Transactional(readOnly = true)
    public PlanMappingSummary summary(Long setupId) {
        var r = setups.require(setupId);
        var summary = summaryOf(r);
        var counts = summary.getCounts();
        var decisions = r.getGoingAwayPlans().stream().collect(Collectors.groupingBy(GoingAwayEntry::decision, Collectors.counting()));
        return new PlanMappingSummary(
                new PlanMappingSummary.NewPlans(counts.get(Classification.NEW).intValue(), summary.unresolvedPlans().size()),
                new PlanMappingSummary.ContinuingPlans(
                        (int) (counts.get(Classification.CONTINUING) + counts.get(Classification.CONTINUING_RENAMED)),
                        counts.get(Classification.CONTINUING_RENAMED).intValue()),
                new PlanMappingSummary.GoingAway(r.getGoingAwayPlans().size(), count(decisions, Decision.PENDING),
                        count(decisions, Decision.CONFIRMED), count(decisions, Decision.KEPT)));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<NewPlanView> newPlans(Long setupId, String search, boolean withoutCarrier, Pageable pageable) {
        var r = setups.require(setupId);
        var summary = summaryOf(r);
        Predicate<String> unresolved = withoutCarrier ? summary.unresolvedPlans()::contains : code -> true;
        var page = setupPlans(r, summary, summary.codesOf(Classification.NEW).stream().filter(unresolved).toList(), search, LIST, pageable);
        var types = benefitTypeRefs();
        return page.map(v -> NewPlanView.of(v, types.apply(v.benefitTypeCode())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<NewPlanView> newPlans(Long setupId, Collection<String> codes) {
        var r = setups.require(setupId);
        var types = benefitTypeRefs();
        return ofSetup(r, codes, LIST).stream().map(v -> NewPlanView.of(v, types.apply(v.benefitTypeCode()))).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ContinuingPlanView> continuingPlans(Long setupId, String search, boolean renamed, Pageable pageable) {
        var r = setups.require(setupId);
        var summary = summaryOf(r);
        var codes = summary.classification().entrySet().stream()
                .filter(e -> renamed ? e.getValue() == Classification.CONTINUING_RENAMED
                        : e.getValue() == Classification.CONTINUING || e.getValue() == Classification.CONTINUING_RENAMED)
                .map(Map.Entry::getKey).toList();
        var page = setupPlans(r, summary, codes, search, CARRIER_ONLY, pageable);
        var types = benefitTypeRefs();
        return page.map(v -> ContinuingPlanView.of(v, types.apply(v.benefitTypeCode()), EffectiveDates.endOrNull(v.endDate())));
    }

    @Override
    @Transactional(readOnly = true)
    public ContinuingPlanView continuingPlan(Long setupId, String code) {
        var r = setups.require(setupId);
        var c = summaryOf(r).classification().get(code);
        if (c != Classification.CONTINUING && c != Classification.CONTINUING_RENAMED) {
            throw ApiException.notFound("Continuing plan " + code + " of setup " + setupId);
        }
        var v = ofSetup(r, List.of(code), EnumSet.of(Include.Plan.CARRIER, Include.Plan.NAME_HISTORY)).get(0);
        return ContinuingPlanView.of(v, benefitTypeRefs().apply(v.benefitTypeCode()), EffectiveDates.endOrNull(v.endDate()));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<GoingAwayPlanView> goingAwayPlans(Long setupId, Decision decision, String search, Pageable pageable) {
        var r = setups.require(setupId);
        var entries = r.getGoingAwayPlans().stream().filter(e -> decision == null || e.decision() == decision).toList();
        var views = goingAway(r, entries).stream()
                .filter(v -> matches(v.code(), v.name(), search))
                .sorted(goingAwayOrder(pageable.getSort()))
                .toList();
        return page(views, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<GoingAwayPlanView> goingAwayPlans(Long setupId, Collection<String> codes) {
        var r = setups.require(setupId);
        var wanted = new HashSet<>(codes);
        return goingAway(r, r.getGoingAwayPlans().stream().filter(e -> wanted.contains(e.planCode())).toList());
    }

    private List<GoingAwayPlanView> goingAway(SetupRequest r, List<GoingAwayEntry> entries) {
        if (entries.isEmpty()) return List.of();
        var byCode = ofSetup(r, entries.stream().map(GoingAwayEntry::planCode).toList(), CARRIER_ONLY).stream()
                .collect(Collectors.toMap(PlanView::code, Function.identity(), (first, other) -> first));
        var types = benefitTypeRefs();
        return entries.stream().map(e -> {
            var plan = byCode.get(e.planCode());
            return GoingAwayPlanView.of(e, plan, plan == null ? null : types.apply(plan.benefitTypeCode()), r.dayBeforeStart());
        }).toList();
    }

    // ---------- live quarter and active plans ----------

    @Override
    @Transactional(readOnly = true)
    public Page<OfferedPlanView> livePlans(String exchange, String quarter, int planYear, String search, Pageable pageable) {
        var start = offerings.requireLive(exchange, quarter, planYear).startDate();
        return activePlans(quarter, start, search, pageable, LIST);
    }

    @Override
    @Transactional(readOnly = true)
    public OfferedPlanView livePlan(String exchange, String quarter, int planYear, String code) {
        var start = offerings.requireLive(exchange, quarter, planYear).startDate();
        var row = plans.plan(quarter, code)
                .filter(p -> !p.effectiveDate().isAfter(start) && !p.endDate().isBefore(start))
                .orElseThrow(() -> ApiException.notFound("Plan " + code + " live in " + exchange + " " + quarter + " " + planYear));
        var view = withIncludes(List.of(PlanView.of(row, PlanStatus.ACTIVE)), quarter, start, LIST).get(0);
        return OfferedPlanView.of(view, benefitTypeRefs().apply(view.benefitTypeCode()));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OfferedPlanView> activePlans(String quarter, LocalDate asOf, String search, Pageable pageable) {
        return activePlans(quarter, asOf != null ? asOf : LocalDate.now(clock), search, pageable, LIST);
    }

    private Page<OfferedPlanView> activePlans(String quarter, LocalDate on, String search, Pageable pageable, Set<Include.Plan> include) {
        requireSortable(pageable.getSort());
        var page = plans.activePlans(quarter, on, search, pageable);
        var views = withIncludes(page.getContent().stream().map(p -> PlanView.of(p, PlanStatus.ACTIVE)).toList(), quarter, on, include);
        var types = benefitTypeRefs();
        return new PageImpl<>(views.stream().map(v -> OfferedPlanView.of(v, types.apply(v.benefitTypeCode()))).toList(),
                pageable, page.getTotalElements());
    }

    // ---------- setup plans ----------

    private static LoadSummary summaryOf(SetupRequest r) {
        return Objects.requireNonNullElseGet(r.getLoadSummary(), LoadSummary::empty);
    }

    /** The setup's plans among {@code codes} (about 850 at most) in one read, filtered, sorted and paged in memory. */
    private Page<PlanView> setupPlans(SetupRequest r, LoadSummary summary, Collection<String> codes, String search,
                                      Set<Include.Plan> include, Pageable pageable) {
        requireSortable(pageable.getSort());
        if (codes.isEmpty()) return Page.empty(pageable);
        var all = plans.plans(r.getOpenEnrollmentQuarter(), codes).stream()
                .map(p -> inSetup(r, summary, p))
                .filter(v -> matches(v.code(), v.name(), search))
                .sorted(comparator(pageable.getSort()))
                .toList();
        var page = page(all, pageable);
        var content = withIncludes(withPreviousBplCarrier(page.getContent(), summary), r.getOpenEnrollmentQuarter(),
                r.getPlanYearStartDate(), include);
        return new PageImpl<>(content, pageable, all.size());
    }

    /** The given plans as the setup sees them, by code. */
    private List<PlanView> ofSetup(SetupRequest r, Collection<String> codes, Set<Include.Plan> include) {
        var summary = summaryOf(r);
        var views = withPreviousBplCarrier(plans.plans(r.getOpenEnrollmentQuarter(), codes).stream().map(p -> inSetup(r, summary, p)).toList(), summary);
        return withIncludes(views, r.getOpenEnrollmentQuarter(), r.getPlanYearStartDate(), include);
    }

    /** DD-5 a, worked out on read for the page's continuing plans with one carrier read (design assumption A1). */
    private List<PlanView> withPreviousBplCarrier(List<PlanView> views, LoadSummary summary) {
        var offeringCarrierOf = new HashMap<String, Long>();
        views.stream().filter(v -> CarrierChanges.appliesTo(v.classification()) && v.offeringCarrierId() != null)
                .forEach(v -> offeringCarrierOf.put(v.code(), v.offeringCarrierId()));
        if (offeringCarrierOf.isEmpty()) return views;
        var previous = carrierChanges.previousBplCarriers(summary.bplCarrierOf(), offeringCarrierOf);
        return views.stream().map(v -> previous.containsKey(v.code()) ? v.withPreviousBplCarrier(previous.get(v.code())) : v).toList();
    }

    /** A plan the setup created stays PENDING until the setup is activated (BR-06). */
    private static PlanView inSetup(SetupRequest r, LoadSummary summary, PlanRow p) {
        var status = r.getId().equals(p.setupRequestId()) && r.getActivatedAt() == null ? PlanStatus.PENDING : PlanStatus.ACTIVE;
        var code = p.code();
        return PlanView.of(p, status).inSetup(summary.classification().get(code), summary.renamedTo().get(code),
                summary.bplCarrierOf().get(code), summary.carrierSuggestion().get(code));
    }

    /** One read per related table for the whole page, never one per plan. */
    private List<PlanView> withIncludes(List<PlanView> views, String quarter, LocalDate on, Set<Include.Plan> include) {
        if (include.isEmpty() || views.isEmpty()) return views;
        var codes = views.stream().map(PlanView::code).toList();
        var carrierIds = views.stream().map(PlanView::offeringCarrierId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, CarrierRef> carrierRefs = include.contains(Include.Plan.CARRIER) ? carriers.refsOn(carrierIds, on) : Map.of();
        Map<String, List<PlanRegion>> regions = include.contains(Include.Plan.REGIONS) ? plans.regionsInEffect(codes, on) : Map.of();
        Map<String, BaseMapping> baseMappings = include.contains(Include.Plan.BASE_MAPPING)
                ? plans.baseMappings(codes, on).stream().collect(Collectors.toMap(BaseMapping::offeringPlanCode, Function.identity(), (first, other) -> first))
                : Map.of();
        Map<String, List<NameRow>> names = include.contains(Include.Plan.NAME_HISTORY) ? plans.nameHistory(quarter, codes) : Map.of();
        return views.stream().map(v -> v.with(
                v.offeringCarrierId() == null ? null : carrierRefs.get(v.offeringCarrierId()),
                include.contains(Include.Plan.REGIONS) ? regions.getOrDefault(v.code(), List.of()) : null,
                baseMappings.get(v.code()),
                include.contains(Include.Plan.NAME_HISTORY) ? names.getOrDefault(v.code(), List.of()) : null)).toList();
    }

    /** Code and name of every benefit type, read once per request; an unknown code keeps a null name. */
    private Function<String, BenefitTypeRef> benefitTypeRefs() {
        var names = benefitTypes.findAll().stream().collect(Collectors.toMap(BenefitType::code, BenefitType::name));
        return code -> code == null ? null : new BenefitTypeRef(code, names.get(code));
    }

    // ---------- helpers ----------

    private static <T> Page<T> page(List<T> all, Pageable pageable) {
        if (pageable.isUnpaged()) return new PageImpl<>(all);
        int from = (int) Math.min(pageable.getOffset(), all.size());
        int to = Math.min(from + pageable.getPageSize(), all.size());
        return new PageImpl<>(all.subList(from, to), pageable, all.size());
    }

    private static int count(Map<Decision, Long> counts, Decision d) {
        return counts.getOrDefault(d, 0L).intValue();
    }

    private static boolean matches(String code, String name, String search) {
        if (search == null || search.isBlank()) return true;
        var text = search.trim().toUpperCase(Locale.ROOT);
        return code.toUpperCase(Locale.ROOT).contains(text) || (name != null && name.toUpperCase(Locale.ROOT).contains(text));
    }

    private static void requireSortable(Sort sort) {
        sort.forEach(o -> {
            if (!SORTABLE.containsKey(o.getProperty())) throw ApiException.field("sort", "Sort by " + String.join(" or ", SORTABLE.keySet()));
        });
    }

    private static Comparator<PlanView> comparator(Sort sort) {
        Comparator<PlanView> result = null;
        for (var order : sort) {
            var next = SORTABLE.get(order.getProperty());
            next = order.isAscending() ? next : next.reversed();
            result = result == null ? next : result.thenComparing(next);
        }
        return result == null ? SORTABLE.get("code") : result.thenComparing(SORTABLE.get("code"));
    }

    private static Comparator<GoingAwayPlanView> goingAwayOrder(Sort sort) {
        var byName = Comparator.comparing(GoingAwayPlanView::name, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
        var byCode = Comparator.comparing(GoingAwayPlanView::code);
        var order = sort.getOrderFor("name");
        if (order != null) return (order.isAscending() ? byName : byName.reversed()).thenComparing(byCode);
        order = sort.getOrderFor("code");
        return order != null && order.isDescending() ? byCode.reversed() : byCode;
    }
}

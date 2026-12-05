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
import com.trinet.hw.bss.datasetup.dto.common.PageInfo;
import com.trinet.hw.bss.datasetup.dto.plan.OfferedPlanView;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingCounts;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingFilter;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingList;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingRow;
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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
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
    /** Codes that contain the searched code: enough rows to find the exact one. */
    private static final int ONE_PLAN_SEARCH = 1000;

    private final SetupRequestService setups;
    private final LiveOfferingService offerings;
    private final PlanDao plans;
    private final CarrierDao carriers;
    private final BenefitTypeDao benefitTypes;
    private final CarrierChanges carrierChanges;
    private final Clock clock;

    // ---------- Phase 03 ----------

    /** What one plan read shows: the list's data plus the name history. */
    private static final Set<Include.Plan> ONE = EnumSet.of(Include.Plan.CARRIER, Include.Plan.REGIONS, Include.Plan.BASE_MAPPING,
            Include.Plan.NAME_HISTORY);

    @Override
    @Transactional(readOnly = true)
    public PlanMappingList planMapping(Long setupId, PlanMappingFilter filter, Pageable pageable) {
        requireSortable(pageable.getSort());
        var r = setups.require(setupId);
        var summary = summaryOf(r);
        var entries = goingAwayByCode(r);
        var codes = allCodes(summary, entries).stream()
                .filter(code -> fits(code, classificationOf(code, summary, entries), filter, summary, entries))
                .toList();
        var all = codes.isEmpty() ? List.<PlanView>of() : plans.plans(r.getOpenEnrollmentQuarter(), codes).stream()
                .map(p -> inSetup(r, summary, p))
                .filter(v -> matches(v.code(), v.name(), filter.search()))
                .sorted(comparator(pageable.getSort()))
                .toList();
        var page = page(all, pageable);
        return new PlanMappingList(rows(r, summary, entries, page.getContent(), LIST),
                new PageInfo(page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages()), counts(r, summary));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanMappingRow> planMapping(Long setupId, Collection<String> codes) {
        var r = setups.require(setupId);
        var summary = summaryOf(r);
        var entries = goingAwayByCode(r);
        var wanted = new LinkedHashSet<>(codes);
        var unknown = wanted.stream().filter(code -> classificationOf(code, summary, entries) == null).sorted().toList();
        if (!unknown.isEmpty()) throw ApiException.notFound("Plans " + unknown + " of setup " + setupId).with("plans", unknown);
        var views = plans.plans(r.getOpenEnrollmentQuarter(), wanted).stream().map(p -> inSetup(r, summary, p)).toList();
        var byCode = rows(r, summary, entries, views, ONE).stream()
                .collect(Collectors.toMap(PlanMappingRow::code, Function.identity(), (first, other) -> first));
        var missing = wanted.stream().filter(code -> !byCode.containsKey(code)).sorted().toList();
        if (!missing.isEmpty()) throw ApiException.notFound("Plans " + missing + " of setup " + setupId).with("plans", missing);
        return wanted.stream().map(byCode::get).toList();
    }

    private List<PlanMappingRow> rows(SetupRequest r, LoadSummary summary, Map<String, GoingAwayEntry> entries, List<PlanView> views,
                                      Set<Include.Plan> include) {
        var complete = withIncludes(withPreviousBplCarrier(views, summary), r.getOpenEnrollmentQuarter(), r.getPlanYearStartDate(), include);
        var types = benefitTypeRefs();
        return complete.stream().map(v -> PlanMappingRow.of(v, classificationOf(v.code(), summary, entries), types.apply(v.benefitTypeCode()),
                EffectiveDates.endOrNull(v.endDate()), entries.get(v.code()), r.dayBeforeStart())).toList();
    }

    /** A plan on the going-away list is GOING_AWAY whatever the load said; null when the code is not a plan of the setup. */
    private static PlanMappingRow.Classification classificationOf(String code, LoadSummary summary, Map<String, GoingAwayEntry> entries) {
        if (entries.containsKey(code)) return PlanMappingRow.Classification.GOING_AWAY;
        var c = summary.classification().get(code);
        return c == null ? null : PlanMappingRow.Classification.of(c);
    }

    private static Set<String> allCodes(LoadSummary summary, Map<String, GoingAwayEntry> entries) {
        var codes = new LinkedHashSet<>(summary.classification().keySet());
        codes.addAll(entries.keySet());
        return codes;
    }

    /** CONTINUING includes RENAMED; withoutCarrier keeps new plans without a carrier; decision keeps going-away plans with it. */
    private static boolean fits(String code, PlanMappingRow.Classification c, PlanMappingFilter f, LoadSummary summary,
                                Map<String, GoingAwayEntry> entries) {
        if (c == null) return false;
        if (f.classification() != null && c != f.classification()
                && !(f.classification() == PlanMappingRow.Classification.CONTINUING && c == PlanMappingRow.Classification.RENAMED)) {
            return false;
        }
        if (f.withoutCarrier() && !(c == PlanMappingRow.Classification.NEW && summary.unresolvedPlans().contains(code))) return false;
        return f.decision() == null || (c == PlanMappingRow.Classification.GOING_AWAY && entries.get(code).decision() == f.decision());
    }

    private static Map<String, GoingAwayEntry> goingAwayByCode(SetupRequest r) {
        var byCode = new LinkedHashMap<String, GoingAwayEntry>();
        r.getGoingAwayPlans().forEach(e -> byCode.putIfAbsent(e.planCode(), e));
        return byCode;
    }

    private static PlanMappingCounts counts(SetupRequest r, LoadSummary summary) {
        var counts = summary.getCounts();
        var decisions = r.getGoingAwayPlans().stream().collect(Collectors.groupingBy(GoingAwayEntry::decision, Collectors.counting()));
        return new PlanMappingCounts(
                new PlanMappingCounts.NewPlanCounts(counts.get(Classification.NEW).intValue(), summary.unresolvedPlans().size()),
                new PlanMappingCounts.ContinuingPlanCounts(
                        (int) (counts.get(Classification.CONTINUING) + counts.get(Classification.CONTINUING_RENAMED)),
                        counts.get(Classification.CONTINUING_RENAMED).intValue()),
                new PlanMappingCounts.GoingAwayCounts(r.getGoingAwayPlans().size(), count(decisions, Decision.PENDING),
                        count(decisions, Decision.CONFIRMED), count(decisions, Decision.KEPT)));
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

    @Override
    @Transactional(readOnly = true)
    public OfferedPlanView activePlan(String quarter, LocalDate asOf, String code) {
        var on = asOf != null ? asOf : LocalDate.now(clock);
        // read through the active-plan query, so plans of a setup that is not activated never appear (BR-06)
        var row = plans.activePlans(quarter, on, code, PageRequest.of(0, ONE_PLAN_SEARCH, Sort.by("code"))).getContent().stream()
                .filter(p -> p.code().equals(code)).findFirst()
                .orElseThrow(() -> ApiException.notFound("Plan " + code + " active in " + quarter + " on " + on));
        var view = withIncludes(List.of(PlanView.of(row, PlanStatus.ACTIVE)), quarter, on, LIST).get(0);
        return OfferedPlanView.of(view, benefitTypeRefs().apply(view.benefitTypeCode()));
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
}

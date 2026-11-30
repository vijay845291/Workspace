package com.trinet.hw.bss.datasetup.service.impl;

import com.trinet.hw.bss.datasetup.dao.LiveOfferingDao;
import com.trinet.hw.bss.datasetup.dao.SetupRequestDao;
import com.trinet.hw.bss.datasetup.dto.LiveOfferingTile;
import com.trinet.hw.bss.datasetup.dto.LiveOfferingTile.Activation;
import com.trinet.hw.bss.datasetup.dto.Offerings;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.model.CohortPlanYear;
import com.trinet.hw.bss.datasetup.model.LiveStatus;
import com.trinet.hw.bss.datasetup.model.RequestStatus;
import com.trinet.hw.bss.datasetup.service.LiveOfferingService;
import com.trinet.hw.bss.datasetup.util.Exchanges;
import com.trinet.hw.bss.datasetup.util.Exchanges.Scope;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * PRD FR-46 — the live offering. A quarter is LIVE when its cohort has a plan year starting in the plan year and no setup for
 * it is in progress (see {@link LiveStatus#of}); plans and configuration are read only for LIVE quarters (BR-06).
 */
@Service
@RequiredArgsConstructor
public class LiveOfferingServiceImpl implements LiveOfferingService {

    private final LiveOfferingDao offering;
    private final SetupRequestDao setups;
    private final Clock clock;

    /** Quarter codes are never shared between exchanges, so a quarter and a plan year identify a scope. */
    private record QuarterYear(String quarter, int planYear) {}

    /** Without a plan year and without any cohort plan year, the tiles of the current year (all NOT_SET_UP). */
    @Override
    @Transactional(readOnly = true)
    public Offerings offerings(Integer planYear) {
        var planYears = offering.cohortPlanYears();
        var years = planYears.stream().map(CohortPlanYear::planYear).distinct().sorted().toList();
        var defaultYear = defaultYear(planYears).orElse(null);
        var shown = planYear != null ? planYear : defaultYear != null ? defaultYear : LocalDate.now(clock).getYear();
        return new Offerings(shown, years, defaultYear, tiles(shown));
    }

    /** The newest plan year in effect today; otherwise the newest plan year with a LIVE quarter. */
    private Optional<Integer> defaultYear(List<CohortPlanYear> planYears) {
        var today = LocalDate.now(clock);
        var inProgress = setups.findNotActivated(RequestStatus.CANCELLED).stream()
                .map(r -> new QuarterYear(r.getOpenEnrollmentQuarter(), r.getPlanYear()))
                .collect(Collectors.toSet());
        return planYears.stream().filter(y -> y.contains(today)).map(CohortPlanYear::planYear).max(Comparator.naturalOrder())
                .or(() -> newestLiveYear(planYears, inProgress));
    }

    private static Optional<Integer> newestLiveYear(List<CohortPlanYear> planYears, Set<QuarterYear> inProgress) {
        return planYears.stream()
                .filter(y -> !inProgress.contains(new QuarterYear(y.quarter(), y.planYear())))
                .map(CohortPlanYear::planYear)
                .max(Comparator.naturalOrder());
    }

    /** Counts for every LIVE tile come from one statement (no query per tile). */
    private List<LiveOfferingTile> tiles(int planYear) {
        var planYearByQuarter = cohortPlanYearByQuarter(planYear);
        // At most one setup per scope is not cancelled (unique open key), so the keys never clash.
        var setupByScope = setups.findInPlanYear(planYear, RequestStatus.CANCELLED).stream()
                .collect(Collectors.toMap(r -> new Scope(r.getExchangeCode(), r.getOpenEnrollmentQuarter()), Function.identity()));
        var liveScopes = Exchanges.SCOPES.stream()
                .filter(s -> status(planYearByQuarter.get(s.quarter()), setupByScope.get(s)) == LiveStatus.LIVE)
                .collect(Collectors.toSet());
        var counts = offering.counts(liveScopes.stream().map(s -> planYearByQuarter.get(s.quarter()).id()).toList());

        return Exchanges.SCOPES.stream().map(s -> {
            var cohortPlanYear = planYearByQuarter.get(s.quarter());
            var setup = setupByScope.get(s);
            if (!liveScopes.contains(s)) {
                return LiveOfferingTile.notLive(s.exchange(), s.quarter(), planYear, status(cohortPlanYear, setup));
            }
            return new LiveOfferingTile(s.exchange(), s.quarter(), planYear, LiveStatus.LIVE, cohortPlanYear.startDate(),
                    cohortPlanYear.endDate(), counts.get(cohortPlanYear.id()), setup == null ? null : Activation.of(setup));
        }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CohortPlanYear requireLive(String exchange, String quarter, int planYear) {
        Exchanges.requireValid(exchange, quarter);
        var cohortPlanYear = cohortPlanYearByQuarter(planYear).get(quarter);
        var setup = setups.findInScope(exchange, quarter, planYear, RequestStatus.CANCELLED).orElse(null);
        if (status(cohortPlanYear, setup) != LiveStatus.LIVE) {
            throw ApiException.notFound("Live offering for %s %s %d".formatted(exchange, quarter, planYear));
        }
        return cohortPlanYear;
    }

    /** One plan year per quarter: the lowest cohort's (rows come lowest cohort first), as elsewhere in the service. */
    private Map<String, CohortPlanYear> cohortPlanYearByQuarter(int planYear) {
        return offering.cohortPlanYearsStartingIn(planYear).stream()
                .collect(Collectors.toMap(CohortPlanYear::quarter, Function.identity(), (first, other) -> first));
    }

    /** Either argument is null when absent; {@code setup} is the scope's setup that is not cancelled. */
    private static LiveStatus status(CohortPlanYear cohortPlanYear, SetupRequest setup) {
        return LiveStatus.of(cohortPlanYear != null, setup != null && setup.getActivatedAt() == null);
    }
}

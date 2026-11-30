package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.Cohort;
import com.trinet.hw.bss.datasetup.dto.config.CohortRequest;
import com.trinet.hw.bss.datasetup.dto.config.CohortView;
import com.trinet.hw.bss.datasetup.dto.config.PlanYearRequest;
import com.trinet.hw.bss.datasetup.service.CohortService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Phase 04, FR-16: cohorts with their plan years. Reads take {@code setupId}, or {@code exchange}, {@code quarter} and
 * {@code planYear} of a live quarter; writes take the setup they belong to.
 */
@RestController
@RequestMapping(Cohort.ROOT)
@RequiredArgsConstructor
public class CohortController {

    private final CohortService cohorts;

    @GetMapping
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public List<CohortView> list(@RequestParam(required = false) Long setupId, @RequestParam(required = false) String exchange,
                                 @RequestParam(required = false) String quarter,
                                 @RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear) {
        return cohorts.cohorts(setupId, exchange, quarter, planYear);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public CohortView create(@RequestParam Long setupId, @Valid @RequestBody CohortRequest req) {
        return cohorts.create(setupId, req);
    }

    @PatchMapping(Cohort.BY_ID)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public CohortView change(@PathVariable Long cohortId, @RequestParam Long setupId, @Valid @RequestBody CohortRequest req) {
        return cohorts.change(setupId, cohortId, req);
    }

    @DeleteMapping(Cohort.BY_ID)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public void remove(@PathVariable Long cohortId, @RequestParam Long setupId) {
        cohorts.remove(setupId, cohortId);
    }

    @PostMapping(Cohort.PLAN_YEARS)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public CohortView.PlanYear addPlanYear(@PathVariable Long cohortId, @RequestParam Long setupId, @Valid @RequestBody PlanYearRequest req) {
        return cohorts.addPlanYear(setupId, cohortId, req);
    }

    @PatchMapping(Cohort.PLAN_YEAR)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public CohortView.PlanYear changePlanYear(@PathVariable Long cohortId, @PathVariable Long planYearId, @RequestParam Long setupId,
                                              @Valid @RequestBody PlanYearRequest req) {
        return cohorts.changePlanYear(setupId, cohortId, planYearId, req);
    }

    @DeleteMapping(Cohort.PLAN_YEAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public void removePlanYear(@PathVariable Long cohortId, @PathVariable Long planYearId, @RequestParam Long setupId) {
        cohorts.removePlanYear(setupId, cohortId, planYearId);
    }
}

package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.Plans;
import com.trinet.hw.bss.datasetup.dto.common.PageResponse;
import com.trinet.hw.bss.datasetup.dto.plan.OfferedPlanView;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.security.Actor;
import com.trinet.hw.bss.datasetup.service.PlanQueryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * FR-30, FR-46: the plans of a quarter. With {@code exchange} and {@code planYear}: the live quarter as in effect on its
 * plan-year start date, for the read-only screens (404 unless the quarter is live). Without them: the active plans on
 * {@code asOf} (default today), for downstream services such as the BSS transactional service; service accounts may use
 * only this form. Plans of a setup that is not activated never appear (BR-06).
 */
@RestController
@RequestMapping(Plans.ROOT)
@RequiredArgsConstructor
public class PlanController {

    /** Up to 1000 so that a screen or a downstream service can read a quarter in one call. */
    private static final int MAX_PAGE_SIZE = 1000;
    private static final String READ = "bss-setup:read";

    private final PlanQueryService plans;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('bss-setup:read', 'bss-setup:active-plans:read')")
    public PageResponse<OfferedPlanView> list(@RequestParam String quarter,
                                              @RequestParam(required = false) String exchange,
                                              @RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear,
                                              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf,
                                              @RequestParam(required = false) @Size(max = 100) String search,
                                              @PageableDefault(size = 50, sort = "code") Pageable pageable) {
        if (pageable.getPageSize() > MAX_PAGE_SIZE) throw ApiException.field("size", "Page size is at most " + MAX_PAGE_SIZE);
        return PageResponse.of(liveQuarter(exchange, planYear, asOf)
                ? plans.livePlans(exchange, quarter, planYear, search, pageable)
                : plans.activePlans(quarter, asOf, search, pageable));
    }

    @GetMapping(Plans.BY_CODE)
    @PreAuthorize("hasAnyAuthority('bss-setup:read', 'bss-setup:active-plans:read')")
    public OfferedPlanView get(@PathVariable @Size(max = 24) String planCode, @RequestParam String quarter,
                               @RequestParam(required = false) String exchange,
                               @RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        return liveQuarter(exchange, planYear, asOf)
                ? plans.livePlan(exchange, quarter, planYear, planCode)
                : plans.activePlan(quarter, asOf, planCode);
    }

    /** exchange and planYear together pick the live quarter (screens only); otherwise the date form. Never both. */
    private static boolean liveQuarter(String exchange, Integer planYear, LocalDate asOf) {
        if (exchange == null && planYear == null) return false;
        if (exchange == null || planYear == null) {
            throw ApiException.field(exchange == null ? "exchange" : "planYear", "Send exchange and planYear together");
        }
        if (asOf != null) {
            throw ApiException.field("asOf", "Send either exchange and planYear (live quarter) or asOf (active plans on a date), not both");
        }
        Actor.requirePermission(READ);
        return true;
    }
}

package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.LivePlans;
import com.trinet.hw.bss.datasetup.dto.common.PageResponse;
import com.trinet.hw.bss.datasetup.dto.plan.OfferedPlanView;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.service.PlanQueryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** FR-46: the plans of a live quarter as in effect on its plan-year start date (404 unless the quarter is LIVE). */
@RestController
@RequestMapping(LivePlans.ROOT)
@RequiredArgsConstructor
public class LivePlanController {

    private static final int MAX_PAGE_SIZE = 1000;

    private final PlanQueryService plans;

    @GetMapping
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public PageResponse<OfferedPlanView> list(@RequestParam String exchange, @RequestParam String quarter,
                                              @RequestParam @Min(1000) @Max(9999) int planYear,
                                              @RequestParam(required = false) @Size(max = 100) String search,
                                              @PageableDefault(size = 50, sort = "code") Pageable pageable) {
        if (pageable.getPageSize() > MAX_PAGE_SIZE) throw ApiException.field("size", "Page size is at most " + MAX_PAGE_SIZE);
        return PageResponse.of(plans.livePlans(exchange, quarter, planYear, search, pageable));
    }

    @GetMapping(LivePlans.BY_CODE)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public OfferedPlanView get(@PathVariable @Size(max = 24) String planCode, @RequestParam String exchange,
                               @RequestParam String quarter, @RequestParam @Min(1000) @Max(9999) int planYear) {
        return plans.livePlan(exchange, quarter, planYear, planCode);
    }
}

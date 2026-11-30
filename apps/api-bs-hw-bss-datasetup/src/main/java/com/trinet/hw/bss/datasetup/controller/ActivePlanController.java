package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.ActivePlans;
import com.trinet.hw.bss.datasetup.dto.common.PageResponse;
import com.trinet.hw.bss.datasetup.dto.plan.OfferedPlanView;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.service.PlanQueryService;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * FR-30, D-30: the active plans of a quarter on a date, with their regions and base plan, for downstream services such as
 * the transactional system. Service accounts hold only this permission.
 */
@RestController
@RequestMapping(ActivePlans.ROOT)
@RequiredArgsConstructor
public class ActivePlanController {

    /** Up to 1000 so that a downstream service can read a quarter in one call. */
    private static final int MAX_PAGE_SIZE = 1000;

    private final PlanQueryService plans;

    /** Without asOf: today. */
    @GetMapping
    @PreAuthorize("hasAnyAuthority('bss-setup:read', 'bss-setup:active-plans:read')")
    public PageResponse<OfferedPlanView> list(@RequestParam String quarter,
                                              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf,
                                              @RequestParam(required = false) @Size(max = 100) String search,
                                              @PageableDefault(size = 50, sort = "code") Pageable pageable) {
        if (pageable.getPageSize() > MAX_PAGE_SIZE) throw ApiException.field("size", "Page size is at most " + MAX_PAGE_SIZE);
        return PageResponse.of(plans.activePlans(quarter, asOf, search, pageable));
    }
}

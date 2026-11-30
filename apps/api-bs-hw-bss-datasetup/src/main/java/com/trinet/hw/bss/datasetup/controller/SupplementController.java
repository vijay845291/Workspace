package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.Supplements;
import com.trinet.hw.bss.datasetup.dto.config.ExcessOptionRequest;
import com.trinet.hw.bss.datasetup.dto.config.ExcessOptionView;
import com.trinet.hw.bss.datasetup.dto.config.VoluntaryPlanTypeRequest;
import com.trinet.hw.bss.datasetup.dto.config.VoluntaryPlanTypeView;
import com.trinet.hw.bss.datasetup.service.SupplementService;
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
 * Phase 04, FR-19: excess options and voluntary plan types of the rule sets. Reads take {@code setupId}, or
 * {@code exchange}, {@code quarter} and {@code planYear} of a live quarter, and optionally {@code ruleSetId}.
 */
@RestController
@RequestMapping(Supplements.ROOT)
@RequiredArgsConstructor
public class SupplementController {

    private final SupplementService supplements;

    @GetMapping(Supplements.EXCESS_OPTIONS)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public List<ExcessOptionView> excessOptions(@RequestParam(required = false) Long setupId, @RequestParam(required = false) String exchange,
                                                @RequestParam(required = false) String quarter,
                                                @RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear,
                                                @RequestParam(required = false) Long ruleSetId) {
        return supplements.excessOptions(setupId, exchange, quarter, planYear, ruleSetId);
    }

    @PostMapping(Supplements.EXCESS_OPTIONS)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public ExcessOptionView createExcessOption(@RequestParam Long setupId, @Valid @RequestBody ExcessOptionRequest req) {
        return supplements.createExcessOption(setupId, req);
    }

    @PatchMapping(Supplements.EXCESS_OPTION)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public ExcessOptionView changeExcessOption(@PathVariable Long optionId, @RequestParam Long setupId,
                                               @Valid @RequestBody ExcessOptionRequest req) {
        return supplements.changeExcessOption(setupId, optionId, req);
    }

    @DeleteMapping(Supplements.EXCESS_OPTION)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public void removeExcessOption(@PathVariable Long optionId, @RequestParam Long setupId) {
        supplements.removeExcessOption(setupId, optionId);
    }

    @GetMapping(Supplements.VOLUNTARY_PLAN_TYPES)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public List<VoluntaryPlanTypeView> voluntaryPlanTypes(@RequestParam(required = false) Long setupId,
                                                          @RequestParam(required = false) String exchange,
                                                          @RequestParam(required = false) String quarter,
                                                          @RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear,
                                                          @RequestParam(required = false) Long ruleSetId) {
        return supplements.voluntaryPlanTypes(setupId, exchange, quarter, planYear, ruleSetId);
    }

    @PostMapping(Supplements.VOLUNTARY_PLAN_TYPES)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public VoluntaryPlanTypeView createVoluntaryPlanType(@RequestParam Long setupId, @Valid @RequestBody VoluntaryPlanTypeRequest req) {
        return supplements.createVoluntaryPlanType(setupId, req);
    }

    @PatchMapping(Supplements.VOLUNTARY_PLAN_TYPE)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public VoluntaryPlanTypeView changeVoluntaryPlanType(@PathVariable Long typeId, @RequestParam Long setupId,
                                                         @Valid @RequestBody VoluntaryPlanTypeRequest req) {
        return supplements.changeVoluntaryPlanType(setupId, typeId, req);
    }

    @DeleteMapping(Supplements.VOLUNTARY_PLAN_TYPE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public void removeVoluntaryPlanType(@PathVariable Long typeId, @RequestParam Long setupId) {
        supplements.removeVoluntaryPlanType(setupId, typeId);
    }
}

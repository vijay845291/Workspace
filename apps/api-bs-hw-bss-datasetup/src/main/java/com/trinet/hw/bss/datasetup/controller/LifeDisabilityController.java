package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.LifeDisability;
import com.trinet.hw.bss.datasetup.dto.config.DisabilityOptionPlanRequest;
import com.trinet.hw.bss.datasetup.dto.config.DisabilityOptionRequest;
import com.trinet.hw.bss.datasetup.dto.config.DisabilityOptionView;
import com.trinet.hw.bss.datasetup.service.LifeDisabilityService;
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
 * Phase 04, FR-19: disability options and the plans they are made of. Reads take {@code setupId}, or {@code exchange},
 * {@code quarter} and {@code planYear} of a live quarter; writes take the setup they belong to.
 */
@RestController
@RequestMapping(LifeDisability.ROOT)
@RequiredArgsConstructor
public class LifeDisabilityController {

    private final LifeDisabilityService options;

    @GetMapping(LifeDisability.OPTIONS)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public List<DisabilityOptionView> list(@RequestParam(required = false) Long setupId, @RequestParam(required = false) String exchange,
                                           @RequestParam(required = false) String quarter,
                                           @RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear) {
        return options.options(setupId, exchange, quarter, planYear);
    }

    @GetMapping(LifeDisability.OPTION)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public DisabilityOptionView get(@PathVariable Long optionId, @RequestParam(required = false) Long setupId,
                                    @RequestParam(required = false) String exchange, @RequestParam(required = false) String quarter,
                                    @RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear) {
        return options.option(optionId, setupId, exchange, quarter, planYear);
    }

    @PostMapping(LifeDisability.OPTIONS)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public DisabilityOptionView create(@RequestParam Long setupId, @Valid @RequestBody DisabilityOptionRequest req) {
        return options.create(setupId, req);
    }

    @PatchMapping(LifeDisability.OPTION)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public DisabilityOptionView change(@PathVariable Long optionId, @RequestParam Long setupId, @Valid @RequestBody DisabilityOptionRequest req) {
        return options.change(setupId, optionId, req);
    }

    /** 409 while a bundle offers the option in the new plan year. */
    @DeleteMapping(LifeDisability.OPTION)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public void remove(@PathVariable Long optionId, @RequestParam Long setupId) {
        options.remove(setupId, optionId);
    }

    @PostMapping(LifeDisability.OPTION_PLANS)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public DisabilityOptionView.OptionPlan addPlan(@PathVariable Long optionId, @RequestParam Long setupId,
                                             @Valid @RequestBody DisabilityOptionPlanRequest req) {
        return options.addPlan(setupId, optionId, req);
    }

    @PatchMapping(LifeDisability.OPTION_PLAN)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public DisabilityOptionView.OptionPlan changePlan(@PathVariable Long optionId, @PathVariable Long planId, @RequestParam Long setupId,
                                                @Valid @RequestBody DisabilityOptionPlanRequest req) {
        return options.changePlan(setupId, optionId, planId, req);
    }

    @DeleteMapping(LifeDisability.OPTION_PLAN)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public void removePlan(@PathVariable Long optionId, @PathVariable Long planId, @RequestParam Long setupId) {
        options.removePlan(setupId, optionId, planId);
    }
}

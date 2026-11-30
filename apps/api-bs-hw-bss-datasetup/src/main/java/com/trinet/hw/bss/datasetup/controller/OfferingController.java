package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.Offering;
import com.trinet.hw.bss.datasetup.dto.Offerings;
import com.trinet.hw.bss.datasetup.service.LiveOfferingService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** FR-46: one tile per exchange and quarter of a plan year, with what is live in it. */
@RestController
@RequestMapping(Offering.ROOT)
@RequiredArgsConstructor
public class OfferingController {

    private final LiveOfferingService offerings;

    /** Without planYear: the default plan year. */
    @GetMapping
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public Offerings offerings(@RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear) {
        return offerings.offerings(planYear);
    }
}

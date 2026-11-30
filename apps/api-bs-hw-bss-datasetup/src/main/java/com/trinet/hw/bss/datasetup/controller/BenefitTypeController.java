package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.BenefitTypes;
import com.trinet.hw.bss.datasetup.dto.BenefitTypeView;
import com.trinet.hw.bss.datasetup.dto.MappingRequest;
import com.trinet.hw.bss.datasetup.dto.NewBenefitType;
import com.trinet.hw.bss.datasetup.service.BenefitTypeService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Phase 02, FR-07, BR-08: benefit types, the ones the setup's load added, and their mapping to a BSS type. */
@RestController
@RequestMapping(BenefitTypes.ROOT)
@RequiredArgsConstructor
public class BenefitTypeController {

    private final BenefitTypeService benefitTypes;

    /** With {@code setupId}: also which types its load added and how many of its plans use each. */
    @GetMapping
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public List<BenefitTypeView> list(@RequestParam(required = false) Long setupId) {
        return benefitTypes.benefitTypes(setupId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public BenefitTypeView create(@RequestParam Long setupId, @Valid @RequestBody NewBenefitType req) {
        return benefitTypes.createBenefitType(setupId, req);
    }

    /** Maps a type the load added to a BSS type; {@code mappedBenefitTypeCode} null clears the mapping. */
    @PutMapping(BenefitTypes.MAPPING)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public BenefitTypeView map(@PathVariable String code, @RequestParam Long setupId, @Valid @RequestBody MappingRequest req) {
        return benefitTypes.mapBenefitType(setupId, code, req.mappedBenefitTypeCode());
    }
}

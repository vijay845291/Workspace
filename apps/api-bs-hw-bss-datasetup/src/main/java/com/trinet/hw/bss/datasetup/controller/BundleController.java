package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.Bundle;
import com.trinet.hw.bss.datasetup.dto.UploadResult;
import com.trinet.hw.bss.datasetup.dto.common.PageResponse;
import com.trinet.hw.bss.datasetup.dto.config.BundlePlanRequest;
import com.trinet.hw.bss.datasetup.dto.config.BundlePlanView;
import com.trinet.hw.bss.datasetup.dto.config.BundleQuarterRequest;
import com.trinet.hw.bss.datasetup.dto.config.BundleRequest;
import com.trinet.hw.bss.datasetup.dto.config.BundleView;
import com.trinet.hw.bss.datasetup.dto.config.DefaultPlansRequest;
import com.trinet.hw.bss.datasetup.dto.config.DisabilityOptionsRequest;
import com.trinet.hw.bss.datasetup.dto.config.NaicsCodesRequest;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.model.UploadTarget;
import com.trinet.hw.bss.datasetup.service.BundleService;
import com.trinet.hw.bss.datasetup.service.UploadService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Phase 04, FR-18, FR-19: bundles. A bundle carries its quarters, NAICS codes, disability options and default plans;
 * its plans are a separate paged list. Reads take {@code setupId}, or {@code exchange}, {@code quarter} and
 * {@code planYear} of a live quarter; writes take the setup they belong to.
 */
@RestController
@RequestMapping(Bundle.ROOT)
@RequiredArgsConstructor
public class BundleController {

    private static final int MAX_PAGE_SIZE = 1000;

    private final BundleService bundles;
    private final UploadService uploads;

    @GetMapping
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public List<BundleView> list(@RequestParam(required = false) Long setupId, @RequestParam(required = false) String exchange,
                                 @RequestParam(required = false) String quarter,
                                 @RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear) {
        return bundles.bundles(setupId, exchange, quarter, planYear);
    }

    @GetMapping(Bundle.BY_ID)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public BundleView get(@PathVariable Long bundleId, @RequestParam(required = false) Long setupId,
                          @RequestParam(required = false) String exchange, @RequestParam(required = false) String quarter,
                          @RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear) {
        return bundles.bundle(bundleId, setupId, exchange, quarter, planYear);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public BundleView create(@RequestParam Long setupId, @Valid @RequestBody BundleRequest req) {
        return bundles.create(setupId, req);
    }

    @PatchMapping(Bundle.BY_ID)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public BundleView change(@PathVariable Long bundleId, @RequestParam Long setupId, @Valid @RequestBody BundleRequest req) {
        return bundles.change(setupId, bundleId, req);
    }

    @DeleteMapping(Bundle.BY_ID)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public void remove(@PathVariable Long bundleId, @RequestParam Long setupId) {
        bundles.remove(setupId, bundleId);
    }

    // ---------- plans ----------

    @GetMapping(Bundle.PLANS)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public PageResponse<BundlePlanView> plans(@PathVariable Long bundleId, @RequestParam(required = false) Long setupId,
                                              @RequestParam(required = false) String exchange, @RequestParam(required = false) String quarter,
                                              @RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear,
                                              @RequestParam(required = false) @Size(max = 100) String search,
                                              @RequestParam(required = false) String benefitTypeCode,
                                              @PageableDefault(size = 50) Pageable pageable) {
        if (pageable.getPageSize() > MAX_PAGE_SIZE) throw ApiException.field("size", "Page size is at most " + MAX_PAGE_SIZE);
        return PageResponse.of(bundles.plans(bundleId, setupId, exchange, quarter, planYear, search, benefitTypeCode, pageable));
    }

    @PostMapping(Bundle.PLANS)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public BundlePlanView addPlan(@PathVariable Long bundleId, @RequestParam Long setupId, @Valid @RequestBody BundlePlanRequest req) {
        return bundles.addPlan(setupId, bundleId, req);
    }

    @PatchMapping(Bundle.PLAN)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public BundlePlanView changePlan(@PathVariable Long bundleId, @PathVariable Long planId, @RequestParam Long setupId,
                                     @Valid @RequestBody BundlePlanRequest req) {
        return bundles.changePlan(setupId, bundleId, planId, req);
    }

    @DeleteMapping(Bundle.PLAN)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public void removePlan(@PathVariable Long bundleId, @PathVariable Long planId, @RequestParam Long setupId) {
        bundles.removePlan(setupId, bundleId, planId);
    }

    /** CSV columns bundle_id, offering_carrier_id, base_benefit_plan_code, benefit_type_code; one result per row. */
    @PostMapping(path = Bundle.PLANS_IMPORT, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public UploadResult importPlans(@RequestParam Long setupId, @RequestPart("file") MultipartFile file) {
        return uploads.upload(UploadTarget.BUNDLE_PLANS, setupId, file);
    }

    // ---------- quarters and NAICS codes ----------

    @PostMapping(Bundle.QUARTERS)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public BundleView.Quarter addQuarter(@PathVariable Long bundleId, @RequestParam Long setupId, @Valid @RequestBody BundleQuarterRequest req) {
        return bundles.addQuarter(setupId, bundleId, req);
    }

    @PatchMapping(Bundle.QUARTER)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public BundleView.Quarter changeQuarter(@PathVariable Long bundleId, @PathVariable Long quarterId, @RequestParam Long setupId,
                                            @Valid @RequestBody BundleQuarterRequest req) {
        return bundles.changeQuarter(setupId, bundleId, quarterId, req);
    }

    @DeleteMapping(Bundle.QUARTER)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public void removeQuarter(@PathVariable Long bundleId, @PathVariable Long quarterId, @RequestParam Long setupId) {
        bundles.removeQuarter(setupId, bundleId, quarterId);
    }

    /** The whole set of NAICS codes that default to the bundle in this quarter. */
    @PutMapping(Bundle.NAICS_CODES)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public BundleView.Quarter setNaicsCodes(@PathVariable Long bundleId, @PathVariable Long quarterId, @RequestParam Long setupId,
                                            @Valid @RequestBody NaicsCodesRequest req) {
        return bundles.setNaicsCodes(setupId, bundleId, quarterId, req.codes());
    }

    // ---------- disability options and default plans ----------

    /** The whole set of disability options the bundle offers. */
    @PutMapping(Bundle.DISABILITY_OPTIONS)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public BundleView setDisabilityOptions(@PathVariable Long bundleId, @RequestParam Long setupId,
                                           @Valid @RequestBody DisabilityOptionsRequest req) {
        return bundles.setDisabilityOptions(setupId, bundleId, req.disabilityOptionIds());
    }

    /** The whole set of default life and disability plans, at most one per benefit type. */
    @PutMapping(Bundle.DEFAULT_PLANS)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public BundleView setDefaultPlans(@PathVariable Long bundleId, @RequestParam Long setupId, @Valid @RequestBody DefaultPlansRequest req) {
        return bundles.setDefaultPlans(setupId, bundleId, req.plans());
    }
}

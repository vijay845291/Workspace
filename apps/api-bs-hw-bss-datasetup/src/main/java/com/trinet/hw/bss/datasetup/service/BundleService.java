package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.config.BundlePlanRequest;
import com.trinet.hw.bss.datasetup.dto.config.BundlePlanView;
import com.trinet.hw.bss.datasetup.dto.config.BundleQuarterRequest;
import com.trinet.hw.bss.datasetup.dto.config.BundleRequest;
import com.trinet.hw.bss.datasetup.dto.config.BundleView;
import com.trinet.hw.bss.datasetup.dto.config.DefaultPlansRequest;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Phase 04, FR-18, FR-19: bundles of a cohort with their plans, quarters, NAICS default codes, disability options and
 * default life and disability plans. Reads take a setup or a live quarter; writes take the setup they belong to. The
 * NAICS codes, disability options and default plans are whole sets as in effect on the plan-year start date.
 */
public interface BundleService {

    List<BundleView> bundles(Long setupId, String exchange, String quarter, Integer planYear);

    BundleView bundle(Long bundleId, Long setupId, String exchange, String quarter, Integer planYear);

    BundleView create(Long setupId, BundleRequest req);

    BundleView change(Long setupId, Long bundleId, BundleRequest req);

    /** Cascades to its plans, quarters, NAICS codes, disability options and default plans. */
    void remove(Long setupId, Long bundleId);

    /** {@code search} matches the base plan code or the carrier name; sorted by base plan code. */
    Page<BundlePlanView> plans(Long bundleId, Long setupId, String exchange, String quarter, Integer planYear, String search,
                               String benefitTypeCode, Pageable pageable);

    BundlePlanView addPlan(Long setupId, Long bundleId, BundlePlanRequest req);

    BundlePlanView changePlan(Long setupId, Long bundleId, Long planId, BundlePlanRequest req);

    void removePlan(Long setupId, Long bundleId, Long planId);

    /** The rule set must belong to the cohort. */
    BundleView.Quarter addQuarter(Long setupId, Long bundleId, BundleQuarterRequest req);

    BundleView.Quarter changeQuarter(Long setupId, Long bundleId, Long quarterId, BundleQuarterRequest req);

    /** Cascades to its NAICS codes. */
    void removeQuarter(Long setupId, Long bundleId, Long quarterId);

    BundleView.Quarter setNaicsCodes(Long setupId, Long bundleId, Long quarterId, Set<String> codes);

    BundleView setDisabilityOptions(Long setupId, Long bundleId, Set<Long> disabilityOptionIds);

    /** At most one plan per benefit type. */
    BundleView setDefaultPlans(Long setupId, Long bundleId, List<DefaultPlansRequest.Plan> plans);
}

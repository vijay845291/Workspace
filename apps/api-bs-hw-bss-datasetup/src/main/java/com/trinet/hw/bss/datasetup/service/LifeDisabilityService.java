package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.config.DisabilityOptionPlanRequest;
import com.trinet.hw.bss.datasetup.dto.config.DisabilityOptionRequest;
import com.trinet.hw.bss.datasetup.dto.config.DisabilityOptionView;
import java.util.List;

/**
 * Phase 04, FR-19: disability options and the plans they are made of. Options are not tied to a cohort, so every option
 * is listed; plan names are those of the scope's quarter.
 */
public interface LifeDisabilityService {

    List<DisabilityOptionView> options(Long setupId, String exchange, String quarter, Integer planYear);

    DisabilityOptionView option(Long optionId, Long setupId, String exchange, String quarter, Integer planYear);

    DisabilityOptionView create(Long setupId, DisabilityOptionRequest req);

    DisabilityOptionView change(Long setupId, Long optionId, DisabilityOptionRequest req);

    /** 409 while a bundle offers it in the new plan year. */
    void remove(Long setupId, Long optionId);

    /** The plan must be in the setup's quarter. */
    DisabilityOptionView.OptionPlan addPlan(Long setupId, Long optionId, DisabilityOptionPlanRequest req);

    DisabilityOptionView.OptionPlan changePlan(Long setupId, Long optionId, Long planId, DisabilityOptionPlanRequest req);

    void removePlan(Long setupId, Long optionId, Long planId);
}

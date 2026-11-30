package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.config.ExcessOptionRequest;
import com.trinet.hw.bss.datasetup.dto.config.ExcessOptionView;
import com.trinet.hw.bss.datasetup.dto.config.VoluntaryPlanTypeRequest;
import com.trinet.hw.bss.datasetup.dto.config.VoluntaryPlanTypeView;
import java.util.List;

/** Phase 04, FR-19: excess options and voluntary plan types of a cohort's rule sets. {@code ruleSetId} filters are optional. */
public interface SupplementService {

    List<ExcessOptionView> excessOptions(Long setupId, String exchange, String quarter, Integer planYear, Long ruleSetId);

    ExcessOptionView createExcessOption(Long setupId, ExcessOptionRequest req);

    ExcessOptionView changeExcessOption(Long setupId, Long optionId, ExcessOptionRequest req);

    void removeExcessOption(Long setupId, Long optionId);

    List<VoluntaryPlanTypeView> voluntaryPlanTypes(Long setupId, String exchange, String quarter, Integer planYear, Long ruleSetId);

    VoluntaryPlanTypeView createVoluntaryPlanType(Long setupId, VoluntaryPlanTypeRequest req);

    VoluntaryPlanTypeView changeVoluntaryPlanType(Long setupId, Long typeId, VoluntaryPlanTypeRequest req);

    void removeVoluntaryPlanType(Long setupId, Long typeId);
}

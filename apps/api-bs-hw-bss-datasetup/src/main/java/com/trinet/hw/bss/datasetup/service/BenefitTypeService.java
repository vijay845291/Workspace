package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.BenefitTypeView;
import com.trinet.hw.bss.datasetup.dto.NewBenefitType;
import java.util.List;

/** Phase 02 — benefit types (FR-07, BR-08). */
public interface BenefitTypeService {

    /** All benefit types; with a setup, also which ones its load added and how many of its plans use each. */
    List<BenefitTypeView> benefitTypes(Long setupRequestId);

    /** A BSS benefit type, for example as a mapping target (DD-2 b); Phase 02 must be editable and the code unused. */
    BenefitTypeView createBenefitType(Long setupRequestId, NewBenefitType req);

    /**
     * Maps a benefit type the setup's load added to an existing BSS type (or clears the mapping with null).
     * The setup's NEW plans whose BPL benefit type is {@code code} follow the mapping.
     */
    BenefitTypeView mapBenefitType(Long setupRequestId, String code, String target);
}

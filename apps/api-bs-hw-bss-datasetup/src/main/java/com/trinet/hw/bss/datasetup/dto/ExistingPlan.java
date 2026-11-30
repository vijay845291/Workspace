package com.trinet.hw.bss.datasetup.dto;

import com.trinet.hw.bss.datasetup.util.EffectiveDates;
import java.time.LocalDate;

public record ExistingPlan(String code, String name, LocalDate endDate, boolean active,
                           String benefitTypeCode, String situs, String planCategoryCode, Long offeringCarrierId) {
    public boolean activeOpenEnded() {
        return active && EffectiveDates.isOpenEnded(endDate);
    }
}

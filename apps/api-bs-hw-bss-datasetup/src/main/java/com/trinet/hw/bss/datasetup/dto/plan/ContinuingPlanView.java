package com.trinet.hw.bss.datasetup.dto.plan;

import com.trinet.hw.bss.datasetup.dto.CarrierRef;
import com.trinet.hw.bss.datasetup.dto.NameRow;
import com.trinet.hw.bss.datasetup.dto.PlanView;
import com.trinet.hw.bss.datasetup.dto.common.BenefitTypeRef;
import java.time.LocalDate;
import java.util.List;

/**
 * A plan BPL sends again (FR-12). {@code newName} is the name it takes from the new plan year when BPL renamed it (null
 * otherwise). {@code previousBplCarrier} is set when BPL now sends it under another BPL carrier than its offering carrier
 * is mapped to. {@code nameHistory} is filled only when one plan is read.
 */
public record ContinuingPlanView(String code, String name, String newName, BenefitTypeRef benefitType, String situs,
                                 String bplCarrier, String previousBplCarrier, CarrierRef carrier, LocalDate effectiveFrom,
                                 LocalDate effectiveTo, List<NameRow> nameHistory) {

    /** {@code v} read with the carrier (and the name history for one plan). */
    public static ContinuingPlanView of(PlanView v, BenefitTypeRef benefitType, LocalDate effectiveTo) {
        return new ContinuingPlanView(v.code(), v.name(), v.newName(), benefitType, v.situs(), v.bplCarrier(),
                v.previousBplCarrier(), v.carrier(), v.effectiveDate(), effectiveTo, v.nameHistory());
    }
}

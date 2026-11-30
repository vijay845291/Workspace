package com.trinet.hw.bss.datasetup.dto;

import java.util.List;

/**
 * An offering carrier with every name it has had. {@code planCount} is the number of plans that use it in the scope read
 * (a setup's quarter, or a live quarter); null when the list was read without a scope.
 */
public record CarrierView(Long id, String name, String bplCarrier, String exclMedPlan, List<NameRow> nameHistory, Long planCount) {

    public static CarrierView of(Long id, String name, String bplCarrier, String exclMedPlan) {
        return new CarrierView(id, name, bplCarrier, exclMedPlan, null, null);
    }

    public CarrierView with(List<NameRow> nameHistory, Long planCount) {
        return new CarrierView(id, name, bplCarrier, exclMedPlan, nameHistory, planCount);
    }
}

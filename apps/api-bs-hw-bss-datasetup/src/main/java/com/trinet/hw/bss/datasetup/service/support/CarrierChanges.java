package com.trinet.hw.bss.datasetup.service.support;

import com.trinet.hw.bss.datasetup.dao.CarrierDao;
import com.trinet.hw.bss.datasetup.model.LoadSummary.Classification;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * BR-15, decision DD-5 a: a continuing plan whose BPL carrier in the setup's snapshot differs from the BPL carrier of its
 * current offering carrier. The plan keeps its offering carrier; the load reports the change (issue CARRIER_CHANGED) and
 * the plan list shows the old BPL carrier. Both use this one comparison.
 */
@Component
@RequiredArgsConstructor
public class CarrierChanges {

    public static final String ISSUE = "CARRIER_CHANGED";

    private static final Set<Classification> CONTINUING = EnumSet.of(Classification.CONTINUING, Classification.CONTINUING_RENAMED);

    private final CarrierDao carriers;

    /**
     * For each given continuing plan, the BPL carrier of its offering carrier when it differs from the plan's BPL carrier
     * in the snapshot; plans without a change are absent. One carrier read for all plans.
     *
     * @param bplCarrierOf      plan code to its BPL carrier in the setup's snapshot
     * @param offeringCarrierOf continuing plan code to its current offering carrier id (null when it has none)
     */
    public Map<String, String> previousBplCarriers(Map<String, String> bplCarrierOf, Map<String, Long> offeringCarrierOf) {
        var ids = offeringCarrierOf.values().stream().filter(Objects::nonNull).collect(Collectors.toSet());
        var bplCarrierOfCarrier = carriers.bplCarriersOf(ids);
        var changed = new HashMap<String, String>();
        offeringCarrierOf.forEach((plan, carrierId) -> {
            var previous = carrierId == null ? null : bplCarrierOfCarrier.get(carrierId);
            var now = bplCarrierOf.get(plan);
            if (previous != null && now != null && !previous.equals(now)) changed.put(plan, previous);
        });
        return changed;
    }

    public static String message(String previous, String now) {
        return "BPL carrier changed from %s to %s; the plan keeps its offering carrier (BR-15)".formatted(previous, now);
    }

    /** Only continuing plans (renamed or not) can carry a carrier change; new plans get a carrier of their BPL carrier. */
    public static boolean appliesTo(Classification classification) {
        return CONTINUING.contains(classification);
    }
}

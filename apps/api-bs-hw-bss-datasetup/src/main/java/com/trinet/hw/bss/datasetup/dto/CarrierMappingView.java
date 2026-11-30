package com.trinet.hw.bss.datasetup.dto;

import java.util.List;

/**
 * One BPL carrier of a setup as the Benefit types and carriers screen shows it: the new plans it sends, how many of them
 * still have no offering carrier, and the offering carriers mapped to it (FR-08).
 */
public record CarrierMappingView(String bplCarrier, long newPlanCount, long newPlansWithoutCarrier,
                                 List<CarrierRef> mappedOfferingCarriers) {}

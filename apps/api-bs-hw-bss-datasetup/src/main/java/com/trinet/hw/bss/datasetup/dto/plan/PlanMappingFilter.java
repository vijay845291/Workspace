package com.trinet.hw.bss.datasetup.dto.plan;

import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingRow.Classification;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry.Decision;

/**
 * Which Phase 03 plans to list. {@code classification} null: every plan; CONTINUING includes RENAMED. {@code withoutCarrier}
 * keeps only new plans without an offering carrier; {@code decision} only going-away plans with that decision; {@code search}
 * matches code or name, ignoring case.
 */
public record PlanMappingFilter(Classification classification, boolean withoutCarrier, Decision decision, String search) {}

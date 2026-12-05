package com.trinet.hw.bss.datasetup.dto.plan;

import com.trinet.hw.bss.datasetup.dto.common.PageInfo;
import java.util.List;

/** One page of a setup's Phase 03 plans, with the counts of every classification for the tiles (not narrowed by the filter). */
public record PlanMappingList(List<PlanMappingRow> content, PageInfo page, PlanMappingCounts counts) {}
